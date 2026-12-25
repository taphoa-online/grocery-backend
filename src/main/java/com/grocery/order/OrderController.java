package com.grocery.order;

import com.grocery.cart.domain.CartToken;
import com.grocery.order.OrderService.PlaceResult;
import com.grocery.order.dto.CheckoutResponse;
import com.grocery.order.dto.OrderPhoneRequest;
import com.grocery.order.dto.OrderResponse;
import com.grocery.order.dto.PlaceOrderRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * API đặt hàng cho máy chủ Next của storefront (docs/api/orders.md). Số điện thoại chỉ đi trong body, không bao giờ nằm
 * trong URL. Chỉ nối dây tới {@link OrderService}.
 */
@RestController
class OrderController {

	static final String CART_TOKEN_HEADER = "X-Cart-Token";

	private final OrderService service;

	OrderController(OrderService service) {
		this.service = service;
	}

	@GetMapping("/api/checkout")
	CheckoutResponse checkout(@RequestHeader(name = CART_TOKEN_HEADER, required = false) String token) {
		return service.checkout(CartToken.parse(token));
	}

	/** {@code 201} khi vừa tạo, {@code 200} khi gửi lại và nhận đơn cũ. */
	@PostMapping("/api/orders")
	ResponseEntity<OrderResponse> place(@RequestHeader(name = CART_TOKEN_HEADER, required = false) String token,
			@Valid @RequestBody PlaceOrderRequest req) {
		PlaceResult result = service.place(CartToken.parse(token), req);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.order());
	}

	@PostMapping("/api/orders/{code}/lookup")
	OrderResponse lookup(@PathVariable String code, @Valid @RequestBody OrderPhoneRequest req) {
		return service.lookup(code, req.phone());
	}

	@PostMapping("/api/orders/{code}/cancel")
	OrderResponse cancel(@PathVariable String code, @Valid @RequestBody OrderPhoneRequest req) {
		return service.cancel(code, req.phone());
	}

}
