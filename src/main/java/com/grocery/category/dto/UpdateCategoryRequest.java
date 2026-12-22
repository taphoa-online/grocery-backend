package com.grocery.category.dto;

import com.grocery.category.domain.CategoryNames;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body {@code PUT /api/admin/categories/{id}}: gửi đủ các trường sửa được. Chuẩn hoá như khi tạo (research.md
 * R3).
 *
 * @param parentId {@code null} = danh mục gốc; khác cha hiện tại = chuyển cha
 * @param visible  bắt buộc
 * @param version  bắt buộc — {@code version} đã đọc, để phát hiện sửa đè (FR-011)
 */
public record UpdateCategoryRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description,
		Long parentId, @NotNull Boolean visible, @NotNull Long version) {

	public UpdateCategoryRequest {
		name = CategoryNames.normalize(name);
		description = CategoryNames.normalizeDescription(description);
	}

}
