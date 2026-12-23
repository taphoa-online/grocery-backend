package com.grocery.product.image;

import com.grocery.common.error.BusinessException;
import com.grocery.product.ProductErrorCode;
import com.grocery.product.image.domain.StoredFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** {@link ImageStore} trên dịch vụ tương thích S3 (local: Silo). */
@Component
class S3ImageStore implements ImageStore {

	private static final Logger log = LoggerFactory.getLogger(S3ImageStore.class);

	private final S3Client s3;

	private final String bucket;

	/** Đã chắc chắn có bucket; về {@code false} sau mỗi lỗi để lần ghi sau kiểm lại. */
	private volatile boolean bucketReady;

	S3ImageStore(S3Client s3, ImageStoreProperties properties) {
		this.s3 = s3;
		this.bucket = properties.bucket();
	}

	/** Báo sớm khi kho chưa sẵn sàng, nhưng app vẫn chạy: chỉ phần ảnh bị ảnh hưởng. */
	@EventListener(ApplicationReadyEvent.class)
	void prepare() {
		try {
			createBucketIfMissing();
		}
		catch (SdkException ex) {
			log.warn("image.store.unavailable bucket={} — ảnh sản phẩm tạm thời không dùng được: {}", bucket,
					ex.getMessage());
		}
	}

	@Override
	public void put(String fileName, byte[] content, String contentType) {
		guarded("put", fileName, () -> {
			// Không thể "ghi lỗi rồi mới tạo bucket": với tệp lớn, lỗi 404 về không kèm mã nên SDK không ném
			// NoSuchBucketException.
			if (!bucketReady) {
				createBucketIfMissing();
			}
			return s3.putObject(r -> r.bucket(bucket).key(fileName).contentType(contentType),
					RequestBody.fromBytes(content));
		});
	}

	@Override
	public Optional<byte[]> get(String fileName) {
		return guarded("get", fileName, () -> {
			try {
				return Optional.of(s3.getObjectAsBytes(r -> r.bucket(bucket).key(fileName)).asByteArray());
			}
			catch (NoSuchKeyException | NoSuchBucketException ex) {
				return Optional.empty();
			}
		});
	}

	@Override
	public void delete(String fileName) {
		guarded("delete", fileName, () -> s3.deleteObject(r -> r.bucket(bucket).key(fileName)));
	}

	@Override
	public List<StoredFile> list() {
		return guarded("list", null,
				() -> s3.listObjectsV2Paginator(r -> r.bucket(bucket))
					.contents()
					.stream()
					.map(o -> new StoredFile(o.key(), o.lastModified()))
					.toList());
	}

	private void createBucketIfMissing() {
		try {
			s3.headBucket(r -> r.bucket(bucket));
		}
		catch (NoSuchBucketException missing) {
			try {
				s3.createBucket(r -> r.bucket(bucket));
				log.info("image.store.bucket.created bucket={}", bucket);
			}
			catch (BucketAlreadyOwnedByYouException createdByAnotherInstance) {
				log.debug("Bucket {} vừa được tạo ở nơi khác", bucket);
			}
		}
		bucketReady = true;
	}

	/** Chi tiết lỗi của kho chỉ vào log, người gọi nhận mã lỗi chung. */
	private <T> T guarded(String action, String fileName, Supplier<T> call) {
		try {
			return call.get();
		}
		catch (SdkException ex) {
			bucketReady = false;
			log.error("image.store.failed action={} file={}", action, fileName, ex);
			throw new BusinessException(ProductErrorCode.PRODUCT_IMAGE_STORE_UNAVAILABLE);
		}
	}

}
