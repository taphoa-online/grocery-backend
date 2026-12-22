package com.grocery.category.domain;

import java.time.Instant;

/**
 * Một danh mục ở dạng dữ liệu thuần (không JPA) — đầu vào cho các hàm pure dựng cây và kiểm quy tắc.
 *
 * @param parentId    {@code null} = danh mục gốc
 * @param description có thể {@code null}
 */
public record CategoryRow(Long id, Long parentId, String name, String slug, String description, boolean visible,
		int sortOrder, long version, Instant createdAt, Instant updatedAt) {

	public boolean isRoot() {
		return parentId == null;
	}

}
