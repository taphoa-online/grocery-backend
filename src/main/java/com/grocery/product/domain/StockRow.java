package com.grocery.product.domain;

import java.time.Instant;

/** Tồn kho của một sản phẩm ở dạng dữ liệu thuần. */
public record StockRow(int quantity, long version, Instant updatedAt) {

	public boolean inStock() {
		return quantity > 0;
	}

}
