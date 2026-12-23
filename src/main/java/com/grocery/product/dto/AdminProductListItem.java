package com.grocery.product.dto;

import java.time.Instant;

/** Một dòng trong danh sách quản trị: như {@link AdminProductResponse} nhưng không có mô tả. */
public record AdminProductListItem(Long id, Long categoryId, String categoryName, String name, String slug,
		String unit, String brand, String sku, String barcode, long price, boolean visible, long version,
		StockResponse stock, Instant createdAt, Instant updatedAt) {
}
