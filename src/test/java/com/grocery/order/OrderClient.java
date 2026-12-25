package com.grocery.order;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.grocery.order.OrderController.CART_TOKEN_HEADER;

/** Đóng vai máy chủ Next của một khách: giữ mã giỏ, thêm món, xem trang thanh toán, đặt và theo dõi đơn. */
final class OrderClient {

	static final String ORDERS = "/api/orders";

	final String phone;

	private final HttpApi api;

	private volatile String token;

	OrderClient(String port, String phone) {
		this.api = new HttpApi(port);
		this.phone = phone;
	}

	String token() {
		return token;
	}

	OrderClient withToken(String token) {
		this.token = token;
		return this;
	}

	OrderClient add(String slug, int quantity) {
		send("POST", "/api/cart/items", "{\"productSlug\":\"%s\",\"quantity\":%d,\"idempotencyKey\":\"%s\"}"
			.formatted(slug, quantity, UUID.randomUUID())).assertStatus(200);
		return this;
	}

	Response cart() {
		return send("GET", "/api/cart", null);
	}

	Response checkout() {
		return send("GET", "/api/checkout", null);
	}

	String quoteId() {
		return checkout().assertStatus(200).json().get("quoteId").asString();
	}

	/** Body hợp lệ; sửa từng trường rồi gọi {@link #place(Map)}. */
	Map<String, Object> body(String quoteId, String method, UUID key) {
		Map<String, Object> body = new HashMap<>();
		body.put("quoteId", quoteId);
		body.put("idempotencyKey", key.toString());
		body.put("paymentMethod", method);
		body.put("recipientName", "Nguyễn Văn Khách");
		body.put("phone", phone);
		body.put("addressLine", "12 Lê Lợi");
		body.put("ward", "Phường Bến Thành");
		body.put("province", "TP. Hồ Chí Minh");
		body.put("note", null);
		return body;
	}

	Response place(Map<String, Object> body) {
		return send("POST", ORDERS, HttpApi.JSON.writeValueAsString(body));
	}

	/** Xem trang thanh toán rồi đặt ngay. */
	Response place(String method) {
		return place(body(quoteId(), method, UUID.randomUUID()));
	}

	/** Đặt thành công và trả mã đơn. */
	String placed(String method) {
		return place(method).assertStatus(201).json().get("code").asString();
	}

	Response lookup(String code) {
		return send("POST", ORDERS + "/" + code + "/lookup", "{\"phone\":\"" + phone + "\"}");
	}

	Response cancel(String code) {
		return send("POST", ORDERS + "/" + code + "/cancel", "{\"phone\":\"" + phone + "\"}");
	}

	Response send(String method, String path, String json) {
		Response r = api.send(method, path, json, token == null ? Map.of() : Map.of(CART_TOKEN_HEADER, token));
		r.raw().headers().firstValue(CART_TOKEN_HEADER).ifPresent(t -> token = t);
		return r;
	}

}
