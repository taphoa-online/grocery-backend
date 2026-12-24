package com.grocery.order.domain;

/** Việc xảy ra với đơn, ghi vào lịch sử. */
public enum OrderEvent {

	PLACED, CONFIRMED, PAYMENT_RECEIVED, SHIPPED, COMPLETED, CANCELLED, REFUNDED

}
