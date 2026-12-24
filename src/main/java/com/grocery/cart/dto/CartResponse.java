package com.grocery.cart.dto;

import java.time.Instant;
import java.util.List;

/**
 * Giỏ hàng trả cho storefront.
 *
 * @param totalQuantity   tổng số lượng mọi món, kể cả món chưa mua được
 * @param subtotal        tổng thành tiền các món mua được ngay
 * @param readyToCheckout có món và mọi món đều mua được
 * @param expiresAt       {@code null} khi chưa có giỏ
 */
public record CartResponse(List<CartItemResponse> items, int itemCount, int totalQuantity, long subtotal,
		boolean readyToCheckout, Instant expiresAt) {
}
