package com.grocery.cart.dto;

import com.grocery.cart.domain.ItemStatus;

/**
 * Một món trong giỏ, thông tin sản phẩm là hiện tại.
 *
 * @param imageUrl      {@code null} khi sản phẩm chưa có ảnh
 * @param price         giá hiện tại; {@code null} khi món đang ẩn
 * @param previousPrice giá lúc khách thêm / sửa, chỉ có khi khác {@code price}
 * @param lineTotal     thành tiền; {@code null} khi món chưa mua được
 */
public record CartItemResponse(String slug, String name, String unit, String imageUrl, int quantity, ItemStatus status,
		Long price, Long previousPrice, Long lineTotal) {
}
