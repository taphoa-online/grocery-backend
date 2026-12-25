package com.grocery.order.dto;

import com.grocery.cart.dto.CartItemResponse;
import com.grocery.order.domain.PaymentMethod;

import java.util.List;

/**
 * Trang thanh toán.
 *
 * @param quoteId          gửi lại khi đặt hàng; {@code null} khi giỏ chưa đặt được
 * @param shippingFee      {@code null} khi giỏ chưa đặt được
 * @param grandTotal       {@code null} khi giỏ chưa đặt được
 * @param freeShippingFrom mức tiền hàng được miễn phí giao; {@code null} = không có
 */
public record CheckoutResponse(String quoteId, List<CartItemResponse> items, long subtotal, long discountTotal,
		Long shippingFee, Long grandTotal, Long freeShippingFrom, boolean readyToCheckout,
		List<PaymentMethod> paymentMethods) {
}
