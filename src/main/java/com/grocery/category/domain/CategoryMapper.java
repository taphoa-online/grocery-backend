package com.grocery.category.domain;

import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;

/** P9 — dựng dữ liệu trả về từ cây danh mục. Bản công khai không bao giờ chứa trường quản trị (FR-012). */
public final class CategoryMapper {

	private CategoryMapper() {
	}

	public static AdminCategoryResponse toAdmin(CategoryNode node) {
		CategoryRow r = node.row();
		return new AdminCategoryResponse(r.id(), r.parentId(), r.name(), r.slug(), r.description(), r.visible(),
				r.sortOrder(), r.version(), r.createdAt(), r.updatedAt(),
				node.children().stream().map(CategoryMapper::toAdmin).toList());
	}

	public static PublicCategoryResponse toPublic(CategoryNode node) {
		CategoryRow r = node.row();
		return new PublicCategoryResponse(r.name(), r.slug(), r.description(),
				node.children().stream().map(CategoryMapper::toPublic).toList());
	}

	public static PublicCategoryDetailResponse toPublicDetail(Found found) {
		CategoryRow r = found.node().row();
		CategoryRow p = found.parent();
		return new PublicCategoryDetailResponse(r.name(), r.slug(), r.description(),
				p == null ? null : new PublicCategoryDetailResponse.ParentRef(p.name(), p.slug()),
				found.node().children().stream().map(CategoryMapper::toPublic).toList());
	}

}
