package com.grocery.order.domain;

import java.time.Instant;

/** Một dòng {@code orders} ở dạng dữ liệu thuần, đầu vào cho {@link OrderMapper}. */
public record OrderRow(long id, String code, OrderStatus status, String recipientName, String phone,
		String addressLine, String ward, String province, String note, long subtotal, long discountTotal,
		long shippingFee, long grandTotal, Instant paymentDueAt, long version, Instant createdAt, Instant updatedAt) {
}
