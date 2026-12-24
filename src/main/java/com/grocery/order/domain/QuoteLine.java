package com.grocery.order.domain;

/** Một món sẽ vào đơn, với tên và giá hiện tại của sản phẩm. */
public record QuoteLine(long productId, String name, String sku, String unit, long unitPrice, int quantity) {

	public long total() {
		return unitPrice * quantity;
	}

}
