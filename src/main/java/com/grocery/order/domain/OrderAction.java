package com.grocery.order.domain;

import java.util.Optional;

/** Thao tác trên đơn đã đặt. Được phép hay không do {@link OrderFlow} quyết định. */
public enum OrderAction {

	/** Chỉ cho COD; đơn chuyển khoản tự xác nhận khi {@link #RECEIVE_PAYMENT}. */
	CONFIRM,

	SHIP,

	COMPLETE,

	CANCEL,

	/** Quản trị viên thấy tiền chuyển khoản đã vào tài khoản. */
	RECEIVE_PAYMENT,

	/** Quản trị viên đã chuyển trả tiền của đơn đã huỷ. */
	REFUND;

	/** Thao tác đưa đơn tới trạng thái CMS yêu cầu; rỗng khi không thao tác nào tới được đó. */
	public static Optional<OrderAction> toReach(OrderStatus status) {
		return switch (status) {
			case PENDING -> Optional.empty();
			case CONFIRMED -> Optional.of(CONFIRM);
			case SHIPPING -> Optional.of(SHIP);
			case COMPLETED -> Optional.of(COMPLETE);
			case CANCELLED -> Optional.of(CANCEL);
		};
	}

	/** Như {@link #toReach(OrderStatus)} cho tiền chuyển khoản. */
	public static Optional<OrderAction> toReach(PaymentStatus status) {
		return switch (status) {
			case PENDING, FAILED -> Optional.empty();
			case SUCCEEDED -> Optional.of(RECEIVE_PAYMENT);
			case REFUNDED -> Optional.of(REFUND);
		};
	}

}
