package com.grocery.product;

import com.grocery.common.error.ErrorCodeSpec;

/**
 * Mã lỗi nghiệp vụ của sản phẩm (docs/api/products.md). Tên mã là hợp đồng với frontend: không đổi tên, không
 * xoá. Thông điệp tiếng Việt ở {@code messages.properties} khoá {@code error.<MÃ>}.
 */
public enum ProductErrorCode implements ErrorCodeSpec {

	/** id/slug không tồn tại, hoặc (công khai) sản phẩm không hiển thị với khách. */
	PRODUCT_NOT_FOUND(404),

	/** {@code categoryId} gửi lên không tồn tại. */
	PRODUCT_CATEGORY_NOT_FOUND(422),

	/** Tên trùng (không phân biệt hoa thường, khoảng trắng, dạng Unicode). */
	PRODUCT_NAME_DUPLICATED(409),

	/** SKU trùng (không phân biệt hoa thường). */
	PRODUCT_SKU_DUPLICATED(409),

	PRODUCT_BARCODE_DUPLICATED(409),

	/** {@code version} của sản phẩm khác bản hiện tại: người khác đã sửa. */
	PRODUCT_VERSION_CONFLICT(409),

	/** {@code version} của tồn kho khác bản hiện tại: số tồn vừa thay đổi. */
	PRODUCT_STOCK_CONFLICT(409),

	/** Sản phẩm đã có trong đơn hàng nên không xoá được, chỉ ẩn được. */
	PRODUCT_IN_USE(409),

	/** Ảnh không tồn tại hoặc thuộc sản phẩm khác. */
	PRODUCT_IMAGE_NOT_FOUND(404),

	/** Nội dung tệp không phải JPEG / PNG / WebP, dù tên tệp là gì. */
	PRODUCT_IMAGE_INVALID(422),

	/** Tham số: {@code max}. */
	PRODUCT_IMAGE_LIMIT_REACHED(422),

	/** Danh sách sắp xếp thiếu, thừa hoặc lặp ảnh. */
	PRODUCT_IMAGE_ORDER_INVALID(422),

	/** Kho ảnh lỗi hoặc không kết nối được; các phần khác vẫn chạy. */
	PRODUCT_IMAGE_STORE_UNAVAILABLE(503);

	private final int httpStatus;

	ProductErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

}
