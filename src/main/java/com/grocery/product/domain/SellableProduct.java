package com.grocery.product.domain;

/**
 * Tình trạng bán hiện tại của một sản phẩm, cho tính năng khác dùng (giỏ hàng, đơn hàng). Dữ liệu nội bộ, không trả thẳng ra API.
 *
 * @param imageUrl ảnh đại diện, {@code null} khi chưa có ảnh
 * @param visible  khách thấy được: cả sản phẩm lẫn danh mục của nó đang hiện
 */
public record SellableProduct(long id, String slug, String name, String sku, String unit, String imageUrl, long price,
		boolean visible, int stock) {
}
