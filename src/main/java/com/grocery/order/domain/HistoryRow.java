package com.grocery.order.domain;

import java.time.Instant;

/** Một dòng {@code order_status_history}. */
public record HistoryRow(OrderEvent event, OrderStatus fromStatus, OrderStatus toStatus, PaymentStatus paymentStatus,
		OrderActor actor, Long adminId, String reason, Instant createdAt) {
}
