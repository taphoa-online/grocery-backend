package com.grocery.product.dto;

import java.time.Instant;
import java.util.List;

/** Một dòng trong danh sách quản trị: như {@link AdminProductResponse} nhưng không có mô tả. */
public record AdminProductListItem(Long id, Long categoryId, String categoryName, String name, String slug,
		String unit, String brand, String sku, String barcode, long price, boolean visible, long version,
		StockResponse stock, List<ImageResponse> images, Instant createdAt, Instant updatedAt) {
}
