package com.grocery.product.dto;

import java.util.List;

/** Chi tiết sản phẩm cho khách. Không chứa trường quản trị hay số tồn (FR-024). */
public record PublicProductDetailResponse(String name, String slug, String description, String unit, String brand,
		long price, boolean inStock, List<String> images, CategoryRef category) {

	/** Danh mục của sản phẩm; {@code parent} là {@code null} khi đó là danh mục gốc (để dựng breadcrumb). */
	public record CategoryRef(String name, String slug, ParentRef parent) {
	}

	public record ParentRef(String name, String slug) {
	}

}
