package com.grocery.category.dto;

import java.time.Instant;
import java.util.List;

/** Danh mục trong API quản trị (contracts/categories-admin.md §AdminCategory). */
public record AdminCategoryResponse(Long id, Long parentId, String name, String slug, String description,
		boolean visible, int sortOrder, long version, Instant createdAt, Instant updatedAt,
		List<AdminCategoryResponse> children) {
}
