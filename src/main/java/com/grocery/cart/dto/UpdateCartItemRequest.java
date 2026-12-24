package com.grocery.cart.dto;

import com.grocery.cart.domain.CartRules;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Body {@code PUT /api/cart/items/{productSlug}}.
 *
 * @param quantity số lượng mới (không phải phần tăng thêm)
 */
public record UpdateCartItemRequest(
		@NotNull @Digits(integer = 18, fraction = 0) @Min(1) @Max(CartRules.MAX_QUANTITY) BigDecimal quantity) {
}
