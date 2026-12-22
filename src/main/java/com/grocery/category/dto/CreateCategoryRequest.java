package com.grocery.category.dto;

import com.grocery.category.domain.CategoryNames;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body {@code POST /api/admin/categories}. Tên và mô tả được chuẩn hoá ngay khi tạo record nên ràng buộc
 * độ dài áp lên giá trị đã chuẩn hoá (research.md R3).
 *
 * @param parentId {@code null} = danh mục gốc
 */
public record CreateCategoryRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description,
		Long parentId) {

	public CreateCategoryRequest {
		name = CategoryNames.normalize(name);
		description = CategoryNames.normalizeDescription(description);
	}

}
