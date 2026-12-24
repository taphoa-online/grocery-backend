package com.grocery.cart;

import com.grocery.cart.CartService.AddResult;
import com.grocery.cart.domain.CartToken;
import com.grocery.cart.dto.AddCartItemRequest;
import com.grocery.cart.dto.CartResponse;
import com.grocery.cart.dto.UpdateCartItemRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API giỏ hàng cho máy chủ Next của storefront (docs/api/cart.md). Mã giỏ chỉ đi qua header {@value #TOKEN_HEADER},
 * không nằm trong URL hay body. {@code Cache-Control: no-store} do Spring Security tự gắn. Chỉ nối dây tới
 * {@link CartService}.
 */
@RestController
@RequestMapping("/api/cart")
class CartController {

	static final String TOKEN_HEADER = "X-Cart-Token";

	private final CartService service;

	CartController(CartService service) {
		this.service = service;
	}

	@GetMapping
	CartResponse get(@RequestHeader(name = TOKEN_HEADER, required = false) String token) {
		return service.get(CartToken.parse(token));
	}

	@PostMapping("/items")
	ResponseEntity<CartResponse> add(@RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@Valid @RequestBody AddCartItemRequest req) {
		AddResult result = service.add(CartToken.parse(token), req);
		ResponseEntity.BodyBuilder response = ResponseEntity.ok();
		result.newToken().ifPresent(t -> response.header(TOKEN_HEADER, t.value()));
		return response.body(result.cart());
	}

	@PutMapping("/items/{productSlug}")
	CartResponse setQuantity(@RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable String productSlug, @Valid @RequestBody UpdateCartItemRequest req) {
		return service.setQuantity(CartToken.parse(token), productSlug, req.quantity().intValueExact());
	}

	@DeleteMapping("/items/{productSlug}")
	CartResponse remove(@RequestHeader(name = TOKEN_HEADER, required = false) String token,
			@PathVariable String productSlug) {
		return service.remove(CartToken.parse(token), productSlug);
	}

}
