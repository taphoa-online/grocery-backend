package com.grocery.category.domain;

import java.util.List;

/** Một nút trong cây danh mục: danh mục gốc kèm các con, hoặc danh mục con ({@code children} rỗng). */
public record CategoryNode(CategoryRow row, List<CategoryNode> children) {

	public CategoryNode {
		children = children == null ? List.of() : List.copyOf(children);
	}

}
