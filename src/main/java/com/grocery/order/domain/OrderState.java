package com.grocery.order.domain;

/** Phần trạng thái quyết định đơn được làm gì tiếp. */
public record OrderState(OrderStatus status, PaymentMethod method, PaymentStatus payment) {
}
