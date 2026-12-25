package com.grocery.product;

import com.grocery.category.CategoryErrorCode;
import com.grocery.category.CategoryService;
import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.common.error.BusinessException;
import com.grocery.common.error.RuleViolation;
import com.grocery.common.text.LikePatterns;
import com.grocery.common.text.Slugs;
import com.grocery.common.text.Texts;
import com.grocery.common.web.PageResponse;
import com.grocery.product.domain.ProductMapper;
import com.grocery.product.domain.ProductRow;
import com.grocery.product.domain.ProductRules;
import com.grocery.product.domain.ProductSearch;
import com.grocery.product.domain.SellableProduct;
import com.grocery.product.domain.Skus;
import com.grocery.product.domain.StockMoves;
import com.grocery.product.domain.StockRow;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.CreateProductRequest;
import com.grocery.product.dto.ProductFilter;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductListItem;
import com.grocery.product.dto.UpdateProductRequest;
import com.grocery.product.dto.UpdateStockRequest;
import com.grocery.product.image.ProductImageService;
import com.grocery.product.image.domain.ImageRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Nối dây cho sản phẩm: khoá → đọc → gọi hàm pure → ghi (constitution I).
 * <p>
 * Thứ tự khoá luôn là: khoá ghi sản phẩm → dòng danh mục → dòng sản phẩm → dòng tồn kho, nhiều dòng thì id tăng dần. Giữ đúng thứ tự này để không khoá chéo.
 */
@Service
@Transactional
public class ProductServiceImpl implements ProductService {

	/** Khoá advisory dành riêng cho ghi sản phẩm. */
	static final long PRODUCT_WRITE_LOCK = 2_004_001L;

	/** Slug dùng khi tên không còn ký tự chữ/số nào (vd. chỉ có emoji). */
	private static final String SLUG_FALLBACK = "san-pham";

	private static final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);

	private final ProductRepository products;

	private final InventoryRepository inventories;

	private final CategoryService categories;

	private final ProductImageService images;

	private final ProductUsage usage;

	private final Clock clock;

	private final TransactionTemplate tx;

	ProductServiceImpl(ProductRepository products, InventoryRepository inventories, CategoryService categories,
			ProductImageService images, ProductUsage usage, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.products = products;
		this.inventories = inventories;
		this.categories = categories;
		this.images = images;
		this.usage = usage;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
	}

	// ---------------------------------------------------------------- đọc (quản trị)

	@Transactional(readOnly = true)
	@Override
	public PageResponse<AdminProductListItem> list(ProductFilter filter, int page, int size) {
		Long categoryId = filter.categoryId();
		Set<Long> scope = categoryId == null ? Set.of() : categories.adminScope(categoryId);
		Page<Product> found = products.search(categoryId == null, scope, filter.visible(),
				LikePatterns.contains(filter.keyword()), newestFirst(page, size));

		Map<Long, StockRow> stocks = stocksOf(found.getContent());
		Map<Long, List<ImageRow>> images = imagesOf(found.getContent());
		Map<Long, String> names = categories.names();
		List<AdminProductListItem> items = found.getContent()
			.stream()
			.map(Product::toRow)
			.map(p -> ProductMapper.toAdminItem(p, stocks.get(p.id()), images.getOrDefault(p.id(), List.of()),
					names.get(p.categoryId())))
			.toList();
		return PageResponse.of(items, page, size, found.getTotalElements());
	}

	@Transactional(readOnly = true)
	@Override
	public AdminProductResponse get(long id) {
		return toAdmin(find(id));
	}

	// ---------------------------------------------------------------- đọc (công khai)

	@Transactional(readOnly = true)
	@Override
	public PageResponse<PublicProductListItem> publicList(String categorySlug, int page, int size) {
		Set<Long> scope = categories.publicScope(categorySlug)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
		Page<Product> found = products.search(false, scope, true, null, newestFirst(page, size));

		Map<Long, StockRow> stocks = stocksOf(found.getContent());
		Map<Long, List<ImageRow>> images = imagesOf(found.getContent());
		List<PublicProductListItem> items = found.getContent()
			.stream()
			.map(Product::toRow)
			.map(p -> ProductMapper.toPublicItem(p, stocks.get(p.id()), images.getOrDefault(p.id(), List.of())))
			.toList();
		return PageResponse.of(items, page, size, found.getTotalElements());
	}

	@Transactional(readOnly = true)
	@Override
	public PublicProductDetailResponse publicBySlug(String slug) {
		Product product = products.findBySlug(slug).filter(p -> p.toRow().visible()).orElseThrow(this::notFound);
		ProductRow row = product.toRow();
		Found category = categories.publicCategory(row.categoryId()).orElseThrow(this::notFound);
		return ProductMapper.toPublicDetail(row, stocksOf(List.of(product)).get(row.id()),
				imagesOf(List.of(product)).getOrDefault(row.id(), List.of()), category);
	}

	// ---------------------------------------------------------------- ghi

	@Override
	public AdminProductResponse create(CreateProductRequest req) {
		products.lockForWrite(PRODUCT_WRITE_LOCK);

		throwIf(ProductRules.checkCategory(categories.lockForReference(req.categoryId())));
		String nameKey = Texts.key(req.name());
		throwIf(ProductRules.checkDuplicates(products.existsByNameKey(nameKey),
				req.sku() != null && products.existsBySku(req.sku()),
				req.barcode() != null && products.existsByBarcode(req.barcode())));

		String sku = req.sku() != null ? req.sku() : nextFreeSku();
		String base = Slugs.slugify(req.name(), SLUG_FALLBACK);
		String slug = Slugs.allocate(base, new HashSet<>(products.findSlugsWithPrefix(base)));
		Instant now = Instant.now(clock);
		Product saved = products.saveAndFlush(new Product(
				new Product.Details(req.categoryId(), req.name(), req.description(), req.unit(), req.brand(), sku,
						req.barcode(), req.price().longValueExact(), req.visible()),
				nameKey, slug, ProductSearch.searchText(req.name(), sku, req.barcode()), now));
		inventories.saveAndFlush(new Inventory(saved.getId(), req.stock().intValueExact(), now));

		log.info("product.created id={} sku={} slug={} categoryId={}", saved.getId(), sku, slug, req.categoryId());
		return toAdmin(saved);
	}

	@Override
	public AdminProductResponse update(long id, UpdateProductRequest req) {
		products.lockForWrite(PRODUCT_WRITE_LOCK);

		Product current = find(id);
		ProductRow before = current.toRow();
		throwIf(ProductRules.checkVersion(req.version(), before.version()));
		throwIf(ProductRules.checkCategory(categories.lockForReference(req.categoryId())));
		String nameKey = Texts.key(req.name());
		throwIf(ProductRules.checkDuplicates(products.existsByNameKeyAndIdNot(nameKey, id),
				products.existsBySkuAndIdNot(req.sku(), id),
				req.barcode() != null && products.existsByBarcodeAndIdNot(req.barcode(), id)));

		long price = req.price().longValueExact();
		current.update(
				new Product.Details(req.categoryId(), req.name(), req.description(), req.unit(), req.brand(),
						req.sku(), req.barcode(), price, req.visible()),
				nameKey, ProductSearch.searchText(req.name(), req.sku(), req.barcode()), Instant.now(clock));
		products.saveAndFlush(current);

		log.info("product.updated id={} price={}->{} visible={}->{} categoryId={}->{}", id, before.price(), price,
				before.visible(), req.visible(), before.categoryId(), req.categoryId());
		return toAdmin(current);
	}

	/** Chỉ khoá dòng tồn kho, không lấy khoá ghi sản phẩm: đơn hàng cũng sẽ trừ kho theo cách này. */
	@Override
	public AdminProductResponse updateStock(long id, UpdateStockRequest req) {
		Inventory current = inventories.findForUpdate(id).orElseThrow(this::notFound);
		StockRow before = current.toRow();
		throwIf(ProductRules.checkStockVersion(req.version(), before.version()));

		int quantity = req.quantity().intValueExact();
		current.setQuantity(quantity, Instant.now(clock));
		inventories.saveAndFlush(current);
		log.info("product.stock.updated id={} quantity={}->{}", id, before.quantity(), quantity);
		return get(id);
	}

	/** Tồn kho và dòng ảnh tự xoá theo nhờ {@code ON DELETE CASCADE}; tệp ảnh xoá sau khi commit. */
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	@Override
	public void delete(long id) {
		images.deleteFiles(tx.execute(s -> deleteRows(id)));
	}

	private List<String> deleteRows(long id) {
		products.lockForWrite(PRODUCT_WRITE_LOCK);

		Product current = find(id);
		List<String> files = images.lockFilesOf(id);
		// Kiểm sau khi đã khoá sản phẩm: đơn đang đặt dở phải ghi xong thì mới tới đây.
		throwIf(ProductRules.checkDeletable(usage.isOrdered(id)));
		products.delete(current);
		products.flush();
		log.info("product.deleted id={} sku={} slug={}", id, current.toRow().sku(), current.toRow().slug());
		return files;
	}

	// ---------------------------------------------------------------- cho tính năng khác

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public Optional<SellableProduct> lockForCart(String slug) {
		Long id = products.lockForReference(slug);
		return id == null ? Optional.empty() : Optional.ofNullable(cartProducts(List.of(id)).get(id));
	}

	@Transactional(readOnly = true)
	@Override
	public Map<Long, SellableProduct> cartProducts(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		List<Product> found = products.findAllById(ids);
		Map<Long, StockRow> stocks = stocksOf(found);
		Map<Long, List<ImageRow>> images = imagesOf(found);
		Set<Long> visibleCategories = categories.visibleIds();
		return found.stream()
			.map(Product::toRow)
			// Vừa bị xoá giữa hai truy vấn: coi như không còn.
			.filter(p -> stocks.containsKey(p.id()))
			.map(p -> ProductMapper.toSellable(p, stocks.get(p.id()), images.getOrDefault(p.id(), List.of()),
					visibleCategories))
			.collect(Collectors.toMap(SellableProduct::id, Function.identity()));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public Map<Long, SellableProduct> lockForOrder(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		products.lockAllForReference(ids);
		inventories.lockAll(ids);
		return cartProducts(ids);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public void takeStock(Map<Long, Integer> quantities) {
		moveStock("product.stock.taken", quantities, stocks -> StockMoves.take(stocks, quantities)
			.orElseThrow(() -> new IllegalStateException("Trừ tồn khi chưa kiểm đủ hàng: " + quantities)));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public void giveBackStock(Map<Long, Integer> quantities) {
		moveStock("product.stock.returned", quantities, stocks -> StockMoves.giveBack(stocks, quantities));
	}

	/** Khoá các dòng tồn theo id tăng dần → đọc → tính → ghi; {@code version} tăng nên form sửa tồn đang mở sẽ báo tải lại. */
	private void moveStock(String event, Map<Long, Integer> quantities,
			UnaryOperator<Map<Long, Integer>> calculation) {
		if (quantities.isEmpty()) {
			return;
		}
		inventories.lockAll(quantities.keySet());
		List<Inventory> rows = inventories.findAllById(quantities.keySet());
		Map<Long, Integer> before = rows.stream()
			.collect(Collectors.toMap(Inventory::getProductId, i -> i.toRow().quantity()));
		Map<Long, Integer> after = calculation.apply(before);
		Instant now = Instant.now(clock);
		rows.forEach(i -> {
			i.setQuantity(after.get(i.getProductId()), now);
			log.info("{} id={} quantity={}->{} requested={}", event, i.getProductId(), before.get(i.getProductId()),
					after.get(i.getProductId()), quantities.get(i.getProductId()));
		});
		inventories.saveAllAndFlush(rows);
	}

	// ---------------------------------------------------------------- tiện ích nối dây

	private Product find(long id) {
		return products.findById(id).orElseThrow(this::notFound);
	}

	private BusinessException notFound() {
		return new BusinessException(ProductErrorCode.PRODUCT_NOT_FOUND);
	}

	/** Số từ sequence có thể trùng mã quản trị viên đã nhập tay → lấy số kế tiếp. */
	private String nextFreeSku() {
		String sku;
		do {
			sku = Skus.generate(products.nextSkuNumber());
		}
		while (products.existsBySku(sku));
		return sku;
	}

	private AdminProductResponse toAdmin(Product product) {
		ProductRow row = product.toRow();
		return ProductMapper.toAdmin(row, stocksOf(List.of(product)).get(row.id()),
				imagesOf(List.of(product)).getOrDefault(row.id(), List.of()), categories.names().get(row.categoryId()));
	}

	/** Tồn kho của cả trang trong một truy vấn (không N+1). */
	private Map<Long, StockRow> stocksOf(List<Product> page) {
		return inventories.findAllById(page.stream().map(Product::getId).toList())
			.stream()
			.collect(Collectors.toMap(Inventory::getProductId, Inventory::toRow));
	}

	private Map<Long, List<ImageRow>> imagesOf(List<Product> page) {
		return images.imagesOf(page.stream().map(Product::getId).toList());
	}

	/** Id tăng dần theo thời điểm tạo nên sắp theo id giảm dần = mới nhất trước, và luôn ổn định. */
	private static Pageable newestFirst(int page, int size) {
		return PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "id"));
	}

	private static void throwIf(Optional<RuleViolation> violation) {
		violation.ifPresent(v -> {
			throw new BusinessException(v.code(), v.params());
		});
	}

}
