package com.grocery.cart;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;

import java.util.Map;
import java.util.UUID;

/** Đóng vai máy chủ Next của một khách: giữ mã giỏ backend trả về và gửi lại ở các lần gọi sau. */
final class CartClient {

	static final String CART = "/api/cart";

	static final String ITEMS = CART + "/items";

	private final HttpApi api;

	private volatile String token;

	CartClient(String port) {
		this.api = new HttpApi(port);
	}

	String token() {
		return token;
	}

	CartClient withToken(String token) {
		this.token = token;
		return this;
	}

	Response get() {
		return send("GET", CART, null);
	}

	Response add(String slug, int quantity) {
		return add(slug, quantity, UUID.randomUUID());
	}

	Response add(String slug, int quantity, UUID key) {
		return send("POST", ITEMS, "{\"productSlug\":\"%s\",\"quantity\":%d,\"idempotencyKey\":\"%s\"}".formatted(slug,
				quantity, key));
	}

	Response set(String slug, int quantity) {
		return send("PUT", ITEMS + "/" + slug, "{\"quantity\":" + quantity + "}");
	}

	Response remove(String slug) {
		return send("DELETE", ITEMS + "/" + slug, null);
	}

	Response send(String method, String path, String json) {
		Response r = api.send(method, path, json, token == null ? Map.of() : Map.of(CartController.TOKEN_HEADER, token));
		r.raw().headers().firstValue(CartController.TOKEN_HEADER).ifPresent(t -> token = t);
		return r;
	}

}
