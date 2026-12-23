package com.grocery.product.dto;

import java.time.Instant;

/** Tồn kho trong phản hồi quản trị; {@code version} dùng khi chỉnh tồn, khác {@code version} của sản phẩm. */
public record StockResponse(int quantity, long version, Instant updatedAt) {
}
