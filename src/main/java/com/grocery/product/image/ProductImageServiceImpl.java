package com.grocery.product.image;

import com.grocery.common.error.BusinessException;
import com.grocery.common.error.ErrorCode;
import com.grocery.common.error.RuleViolation;
import com.grocery.common.order.OrderPlanner;
import com.grocery.product.ProductErrorCode;
import com.grocery.product.domain.ProductMapper;
import com.grocery.product.dto.ImageResponse;
import com.grocery.product.dto.ReorderImagesRequest;
import com.grocery.product.image.domain.ImageFiles;
import com.grocery.product.image.domain.ImageFiles.ImageType;
import com.grocery.product.image.domain.ImageMetadata;
import com.grocery.product.image.domain.ImageRow;
import com.grocery.product.image.domain.ImageRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nối dây giữa kho ảnh và bảng {@code product_image} (research R5).
 * <p>
 * Không giữ transaction khi gọi kho: thêm ảnh ghi kho trước rồi mới ghi bảng, gỡ ảnh xoá bảng trước rồi mới xoá kho.
 * Hỏng ở bước nào cũng chỉ để lại tệp thừa, không bao giờ có dòng trỏ tới tệp chưa tồn tại.
 */
@Service
class ProductImageServiceImpl implements ProductImageService {

	private static final Logger log = LoggerFactory.getLogger(ProductImageServiceImpl.class);

	private final ProductImageRepository images;

	private final ImageStore store;

	private final Clock clock;

	private final TransactionTemplate tx;

	ProductImageServiceImpl(ProductImageRepository images, ImageStore store, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.images = images;
		this.store = store;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
	}

	@Override
	public ImageResponse add(long productId, byte[] content) {
		// Kiểm nhanh trước để không ghi kho vô ích; kiểm lại dưới khoá khi ghi bảng.
		if (!images.productExists(productId)) {
			throw productNotFound();
		}
		ImageType type = ImageFiles.detect(content).orElseThrow(ProductImageServiceImpl::imageInvalid);
		// Ảnh xem được công khai: không bao giờ ghi nguyên tệp gốc vào kho, vì có thể kèm vị trí chụp.
		byte[] clean = ImageMetadata.strip(type, content).orElseThrow(ProductImageServiceImpl::imageInvalid);
		throwIf(ImageRules.checkLimit(images.countByProductId(productId)));

		String fileName = ImageFiles.fileName(UUID.randomUUID(), type);
		store.put(fileName, clean, type.contentType());
		ImageRow saved;
		try {
			saved = tx.execute(s -> insert(productId, fileName, clean.length));
		}
		catch (RuntimeException ex) {
			deleteFiles(List.of(fileName));
			throw ex;
		}
		log.info("product.image.added productId={} imageId={} file={} bytes={} removedBytes={}", productId, saved.id(),
				fileName, clean.length, content.length - clean.length);
		return ProductMapper.toImage(saved);
	}

	private ImageRow insert(long productId, String fileName, int sizeBytes) {
		lockProduct(productId);
		throwIf(ImageRules.checkLimit(images.countByProductId(productId)));
		int sortOrder = ImageRules.nextSortOrder(images.maxSortOrder(productId));
		return images.saveAndFlush(new ProductImage(productId, fileName, sizeBytes, sortOrder, Instant.now(clock)))
			.toRow();
	}

	@Transactional
	@Override
	public void reorder(long productId, ReorderImagesRequest req) {
		lockProduct(productId);
		List<Long> current = rowsOf(productId).stream().map(ImageRow::id).toList();
		Map<Long, Integer> positions = OrderPlanner.plan(current, req.orderedIds())
			.orElseThrow(() -> new BusinessException(ProductErrorCode.PRODUCT_IMAGE_ORDER_INVALID));

		positions.forEach(images::updateSortOrder);
		log.info("product.image.reordered productId={} count={}", productId, positions.size());
	}

	@Override
	public void remove(long productId, long imageId) {
		String fileName = tx.execute(s -> {
			lockProduct(productId);
			ProductImage image = images.findByIdAndProductId(imageId, productId)
				.orElseThrow(() -> new BusinessException(ProductErrorCode.PRODUCT_IMAGE_NOT_FOUND));
			images.delete(image);
			return image.toRow().fileName();
		});
		deleteFiles(List.of(fileName));
		log.info("product.image.removed productId={} imageId={} file={}", productId, imageId, fileName);
	}

	@Override
	public ImageContent open(String fileName) {
		return ImageFiles.typeOf(fileName)
			.flatMap(type -> store.get(fileName).map(bytes -> new ImageContent(type, bytes)))
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	@Transactional(readOnly = true)
	@Override
	public Map<Long, List<ImageRow>> imagesOf(Collection<Long> productIds) {
		if (productIds.isEmpty()) {
			return Map.of();
		}
		return images.findOrdered(productIds)
			.stream()
			.map(ProductImage::toRow)
			.collect(Collectors.groupingBy(ImageRow::productId));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public List<String> lockFilesOf(long productId) {
		lockProduct(productId);
		return rowsOf(productId).stream().map(ImageRow::fileName).toList();
	}

	@Override
	public void deleteFiles(List<String> fileNames) {
		try {
			fileNames.forEach(store::delete);
		}
		catch (BusinessException ex) {
			// Dừng ngay ở tệp đầu tiên lỗi: kho đang hỏng thì các tệp sau cũng chỉ chờ hết giờ.
			log.warn("product.image.files.left files={} — kho ảnh lỗi, tệp thừa còn lại trong kho", fileNames);
		}
	}

	// ---------------------------------------------------------------- tiện ích nối dây

	private List<ImageRow> rowsOf(long productId) {
		return images.findOrdered(List.of(productId)).stream().map(ProductImage::toRow).toList();
	}

	private void lockProduct(long productId) {
		if (images.lockProduct(productId) == null) {
			throw productNotFound();
		}
	}

	private static BusinessException productNotFound() {
		return new BusinessException(ProductErrorCode.PRODUCT_NOT_FOUND);
	}

	private static BusinessException imageInvalid() {
		return new BusinessException(ProductErrorCode.PRODUCT_IMAGE_INVALID);
	}

	private static void throwIf(Optional<RuleViolation> violation) {
		violation.ifPresent(v -> {
			throw new BusinessException(v.code(), v.params());
		});
	}

}
