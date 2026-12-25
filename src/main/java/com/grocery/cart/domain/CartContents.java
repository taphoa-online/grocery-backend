package com.grocery.cart.domain;

import java.time.Instant;
import java.util.List;

/**
 * Nội dung một giỏ còn hạn, cho tính năng đặt hàng.
 *
 * @param rows các món, đúng thứ tự khách thêm vào
 */
public record CartContents(long cartId, List<CartItemRow> rows, Instant expiresAt) {
}
