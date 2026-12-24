package com.grocery.cart.domain;

import java.util.UUID;

/**
 * Một dòng {@code cart_item} ở dạng dữ liệu thuần.
 *
 * @param priceWhenAdded giá lúc khách thêm / sửa gần nhất, chỉ để báo giá đổi
 * @param lastAddKey     khoá của lần thêm gần nhất, có thể {@code null}
 */
public record CartItemRow(long productId, int quantity, long priceWhenAdded, UUID lastAddKey) {
}
