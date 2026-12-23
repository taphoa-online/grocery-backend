package com.grocery.product.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Body {@code PUT /api/admin/products/{id}/images/order}.
 *
 * @param orderedIds đúng mọi ảnh hiện có của sản phẩm, mỗi id một lần; ảnh đầu tiên là ảnh đại diện
 */
public record ReorderImagesRequest(@NotNull List<Long> orderedIds) {
}
