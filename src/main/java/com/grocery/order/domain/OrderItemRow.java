package com.grocery.order.domain;

/** Một dòng {@code order_item}: tên, SKU, đơn vị, giá là của lúc đặt. */
public record OrderItemRow(long productId, String name, String sku, String unit, long unitPrice, int quantity,
		long lineTotal) {
}
