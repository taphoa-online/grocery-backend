package com.grocery.product;

import com.grocery.common.web.PageResponse;
import com.grocery.product.domain.SellableProduct;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.CreateProductRequest;
import com.grocery.product.dto.ProductFilter;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductListItem;
import com.grocery.product.dto.UpdateProductRequest;
import com.grocery.product.dto.UpdateStockRequest;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Hợp đồng nghiệp vụ sản phẩm. Cài đặt ở {@link ProductServiceImpl}.
 * <p>
 * Tạo / sửa / xoá sản phẩm phải đi qua đây (không ghi thẳng bằng repository) vì mỗi thao tác lấy khoá advisory
 * trước khi kiểm trùng.
 */
public interface ProductService {

	/** Mới nhất trước. {@code page} tính từ 1. */
	PageResponse<AdminProductListItem> list(ProductFilter filter, int page, int size);

	AdminProductResponse get(long id);

	/** Sản phẩm khách thấy khi mở một danh mục (danh mục gốc gồm cả các con đang hiện), mới nhất trước. */
	PageResponse<PublicProductListItem> publicList(String categorySlug, int page, int size);

	/** Slug lạ, sản phẩm ẩn và sản phẩm thuộc danh mục ẩn trả cùng một lỗi để không lộ sản phẩm ẩn. */
	PublicProductDetailResponse publicBySlug(String slug);

	/** Thứ tự kiểm tra theo hợp đồng: danh mục → trùng tên → trùng SKU → trùng mã vạch. */
	AdminProductResponse create(CreateProductRequest req);

	/** Thứ tự kiểm tra theo hợp đồng: tồn tại → version → danh mục → trùng tên → SKU → mã vạch. */
	AdminProductResponse update(long id, UpdateProductRequest req);

	/** Đặt số tồn mới; không đổi {@code version} hay thông tin của sản phẩm (FR-017). */
	AdminProductResponse updateStock(long id, UpdateStockRequest req);

	/** Xoá hẳn cùng tồn kho, kể cả còn hàng (FR-019). Đã có trong đơn hàng thì bị chặn. */
	void delete(long id);

	// ---------------------------------------------------------------- cho tính năng khác (giỏ hàng)

	/**
	 * Gọi trong transaction trước khi ghi bản ghi trỏ tới sản phẩm: giữ sản phẩm không bị xoá tới hết transaction,
	 * không cản CMS sửa giá hay tồn kho. Sản phẩm đang ẩn vẫn được trả ({@code visible = false}); slug lạ → rỗng.
	 */
	Optional<SellableProduct> lockForCart(String slug);

	/** Tình trạng hiện tại của nhiều sản phẩm theo id; sản phẩm không còn tồn tại thì không có trong kết quả. */
	Map<Long, SellableProduct> cartProducts(Collection<Long> ids);

	// ---------------------------------------------------------------- cho đơn hàng (gọi trong transaction có sẵn)

	/**
	 * Khoá sản phẩm và số tồn tới hết transaction rồi trả tình trạng mới nhất: từ lúc này không ai lấy mất hàng. Sản phẩm
	 * không còn tồn tại thì không có trong kết quả.
	 */
	Map<Long, SellableProduct> lockForOrder(Collection<Long> ids);

	/**
	 * Trừ tồn. Phải gọi {@link #lockForOrder} và kiểm đủ hàng trước; vẫn thiếu là lỗi lập trình.
	 *
	 * @param quantities số lượng theo id sản phẩm
	 */
	void takeStock(Map<Long, Integer> quantities);

	/** Hoàn tồn khi huỷ đơn, kể cả sản phẩm đang ẩn. */
	void giveBackStock(Map<Long, Integer> quantities);

}
