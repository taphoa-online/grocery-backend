package com.grocery.cart;

import com.grocery.common.error.ErrorCodeSpec;

/**
 * Mã lỗi nghiệp vụ của giỏ hàng. Tên mã là hợp đồng với frontend: không đổi tên, không xoá. Thông điệp tiếng Việt ở
 * {@code messages.properties} khoá {@code error.<MÃ>}.
 */
public enum CartErrorCode implements ErrorCodeSpec {

	/** Sửa số lượng một món không có trong giỏ (vd. vừa bỏ ở tab khác). */
	CART_ITEM_NOT_FOUND(404),

	/** Tham số: {@code max}. */
	CART_ITEM_LIMIT_REACHED(422),

	/** Cộng dồn vượt số lượng tối đa mỗi món. Tham số: {@code max}. */
	CART_QUANTITY_LIMIT_REACHED(422),

	/** Tham số: {@code max} = số còn mua được. */
	CART_STOCK_INSUFFICIENT(422);

	private final int httpStatus;

	CartErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

}
