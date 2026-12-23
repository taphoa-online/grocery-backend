package com.grocery.product.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Body {@code PUT /api/admin/products/{id}/stock}.
 *
 * @param quantity số tồn mới (không phải phần tăng / giảm)
 * @param version  {@code stock.version} đã đọc, khác {@code version} của sản phẩm
 */
public record UpdateStockRequest(
		@NotNull @Digits(integer = 18, fraction = 0) @Min(0) @Max(1_000_000) BigDecimal quantity,
		@NotNull Long version) {
}
