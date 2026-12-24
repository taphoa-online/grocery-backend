package com.grocery.cart.dto;

import com.grocery.cart.domain.CartRules;
import com.grocery.common.text.Slugs;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Body {@code POST /api/cart/items}.
 *
 * @param quantity       số thêm vào, cộng dồn với số đang có
 * @param idempotencyKey UUID cho một lần khách bấm "Thêm"; gửi lại cùng khoá thì không cộng nữa
 */
public record AddCartItemRequest(
		@NotBlank @Size(max = Slugs.MAX_LENGTH) @Pattern(regexp = "[a-z0-9-]*") String productSlug,
		@NotNull @Digits(integer = 18, fraction = 0) @Min(1) @Max(CartRules.MAX_QUANTITY) BigDecimal quantity,
		@NotNull @Pattern(
				regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String idempotencyKey) {
}
