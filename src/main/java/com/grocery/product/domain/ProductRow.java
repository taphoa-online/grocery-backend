package com.grocery.product.domain;

import java.time.Instant;

/**
 * Một sản phẩm ở dạng dữ liệu thuần (không JPA) — đầu vào cho các hàm pure dựng dữ liệu trả về.
 * {@code description}, {@code brand}, {@code barcode} có thể {@code null}.
 */
public record ProductRow(Long id, Long categoryId, String name, String slug, String description, String unit,
		String brand, String sku, String barcode, long price, boolean visible, long version, Instant createdAt,
		Instant updatedAt) {
}
