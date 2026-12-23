package com.grocery.product.dto;

import java.time.Instant;
import java.util.List;

/** Chi tiết sản phẩm cho CMS ({@code AdminProduct} trong docs/api/products.md). */
public record AdminProductResponse(Long id, Long categoryId, String categoryName, String name, String slug,
		String description, String unit, String brand, String sku, String barcode, long price, boolean visible,
		long version, StockResponse stock, List<ImageResponse> images, Instant createdAt, Instant updatedAt) {
}
