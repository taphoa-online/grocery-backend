package com.grocery.category.dto;

import java.util.List;

/**
 * Danh mục trong API công khai (contracts/categories-public.md). Cố ý không có id, version, visible,
 * sortOrder, createdAt, updatedAt (FR-012).
 */
public record PublicCategoryResponse(String name, String slug, String description,
		List<PublicCategoryResponse> children) {
}
