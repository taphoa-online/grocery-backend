package com.grocery.order;

import com.grocery.common.error.ErrorCodeSpec;

/**
 * Mã lỗi nghiệp vụ của đơn hàng. Tên mã là hợp đồng với frontend: không đổi tên, không xoá. Thông điệp tiếng Việt ở
 * {@code messages.properties} khoá {@code error.<MÃ>}.
 */
public enum OrderErrorCode implements ErrorCodeSpec {

	/** Sai mã đơn hoặc sai số điện thoại trả cùng một lỗi, để không dò được mã đơn. */
	ORDER_NOT_FOUND(404),

	/** Khoá chống gửi lại đã dùng cho đơn của số điện thoại khác. */
	ORDER_IDEMPOTENCY_CONFLICT(409),

	ORDER_CART_EMPTY(422),

	/** Có món vừa hết, thiếu hàng hoặc bị ẩn. */
	ORDER_CART_NOT_READY(409),

	/** Giá, phí hoặc giỏ đã khác lúc khách xem trang thanh toán. */
	ORDER_QUOTE_CHANGED(409),

	ORDER_PAYMENT_METHOD_UNAVAILABLE(422),

	/** Tham số: {@code max}. */
	ORDER_OPEN_LIMIT_REACHED(422),

	/** Khách huỷ đơn mà cửa hàng đã xác nhận. */
	ORDER_CANNOT_CANCEL(409),

	/** {@code version} khác bản hiện tại: người khác vừa thao tác trên đơn. */
	ORDER_VERSION_CONFLICT(409),

	/** Trạng thái hiện tại không cho phép thao tác này. */
	ORDER_INVALID_TRANSITION(409);

	private final int httpStatus;

	OrderErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

}
