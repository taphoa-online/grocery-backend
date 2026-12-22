package com.grocery.category.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Body {@code PUT /api/admin/categories/order}: thứ tự mới của một cấp (FR-010).
 *
 * @param parentId   {@code null} = cấp gốc; số = các con của danh mục gốc đó
 * @param orderedIds đúng mọi danh mục hiện có ở cấp đó, mỗi id một lần (kiểm bởi {@code OrderPlanner})
 */
public record ReorderCategoriesRequest(Long parentId, @NotNull List<Long> orderedIds) {
}
