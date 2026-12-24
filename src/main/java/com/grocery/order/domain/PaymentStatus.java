package com.grocery.order.domain;

/** Trạng thái tiền của đơn. Đơn đã huỷ mà {@link #SUCCEEDED} nghĩa là cần hoàn tiền. */
public enum PaymentStatus {

	PENDING,

	SUCCEEDED,

	/** Đơn huỷ khi chưa nhận tiền. */
	FAILED,

	REFUNDED

}
