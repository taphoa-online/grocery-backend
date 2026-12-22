package com.grocery.category.dto;

import java.util.List;

/**
 * Một danh mục mở theo slug (contracts/categories-public.md). {@code parent} có giá trị với danh mục con
 * (để dựng breadcrumb), {@code null} với danh mục gốc.
 */
public record PublicCategoryDetailResponse(String name, String slug, String description, ParentRef parent,
		List<PublicCategoryResponse> children) {

	/** Tên và slug của danh mục cha. */
	public record ParentRef(String name, String slug) {
	}

}
