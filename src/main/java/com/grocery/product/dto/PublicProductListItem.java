package com.grocery.product.dto;

/**
 * Một sản phẩm trong danh sách cho khách. Không chứa trường quản trị hay số tồn (FR-024).
 *
 * @param imageUrl ảnh đại diện; {@code null} khi chưa có ảnh
 */
public record PublicProductListItem(String name, String slug, String unit, String brand, long price,
		boolean inStock, String imageUrl) {
}
