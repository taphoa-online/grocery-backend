package com.grocery.order.dto;

import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentStatus;

import java.time.Instant;

/** @param needsRefund đơn đã huỷ nhưng đang giữ tiền của khách */
public record AdminOrderListItem(long id, String code, OrderStatus status, PaymentMethod paymentMethod,
		PaymentStatus paymentStatus, boolean needsRefund, String recipientName, String phone, long grandTotal,
		Instant paymentDueAt, Instant createdAt) {
}
