package com.grocery.order.domain;

import java.time.Instant;

/** Một dòng {@code payment}. */
public record PaymentRow(PaymentMethod method, PaymentStatus status, long amount, String reference, Instant paidAt,
		Instant refundedAt) {
}
