package com.grocery.order;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.MutableClock;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Trang thanh toán và đặt hàng: đúng tiền, trừ tồn đúng một lần, lỗi thì không đổi gì. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderPlaceIT {

	private static final String PHONE = "0901234567";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	OrderTestData data;

	OrderClient client;

	long category;

	long coca;

	long pepsi;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		pepsi = data.products.product("pepsi", category, true, 10);
		client = newClient(PHONE);
	}

	@AfterEach
	void tearDown() {
		clock.reset();
	}

	private OrderClient newClient(String phone) {
		return new OrderClient(env.getProperty("local.server.port"), phone);
	}

	private void assertNothingHappened() {
		assertThat(data.count("orders")).isZero();
		assertThat(data.stock(coca)).isEqualTo(10);
		assertThat(client.cart().json().get("itemCount").asInt()).isEqualTo(1);
	}

	// ---------------------------------------------------------------- trang thanh toán

	@Test
	void checkoutShowsMoneyWithoutHoldingStock() {
		JsonNode page = client.add("coca", 2).checkout().assertStatus(200).json();

		assertThat(page.get("quoteId").asString()).hasSize(64);
		assertThat(page.get("subtotal").asLong()).isEqualTo(20_000);
		assertThat(page.get("shippingFee").asLong()).isEqualTo(20_000);
		assertThat(page.get("grandTotal").asLong()).isEqualTo(40_000);
		assertThat(page.get("freeShippingFrom").asLong()).isEqualTo(300_000);
		assertThat(page.get("readyToCheckout").asBoolean()).isTrue();
		assertThat(page.get("paymentMethods").toString()).isEqualTo("[\"COD\",\"BANK_TRANSFER\"]");
		assertThat(page.get("items").get(0).get("slug").asString()).isEqualTo("coca");
		assertThat(data.stock(coca)).isEqualTo(10);
	}

	@Test
	void checkoutWithoutCartOrWithSoldOutItem() {
		JsonNode empty = client.checkout().assertStatus(200).json();
		assertThat(empty.get("quoteId").isNull()).isTrue();
		assertThat(empty.get("readyToCheckout").asBoolean()).isFalse();

		client.add("coca", 2);
		jdbc.update("update inventory set quantity = 1");
		JsonNode soldOut = client.checkout().assertStatus(200).json();
		assertThat(soldOut.get("quoteId").isNull()).isTrue();
		assertThat(soldOut.get("grandTotal").isNull()).isTrue();
		assertThat(soldOut.get("items").get(0).get("status").asString()).isEqualTo("INSUFFICIENT_STOCK");
	}

	// ---------------------------------------------------------------- đặt thành công

	@Test
	void codOrder() {
		client.add("pepsi", 1).add("coca", 2);

		JsonNode order = client.place("COD").assertStatus(201).json();

		assertThat(order.get("code").asString()).matches("DH[2-9A-HJKMNP-Z]{8}");
		assertThat(order.get("status").asString()).isEqualTo("PENDING");
		assertThat(order.get("paymentStatus").asString()).isEqualTo("PENDING");
		assertThat(order.get("canCancel").asBoolean()).isTrue();
		assertThat(order.get("recipientName").asString()).isEqualTo("Nguyễn Văn Khách");
		assertThat(order.get("items").get(0).get("slug").asString()).as("đúng thứ tự trong giỏ").isEqualTo("pepsi");
		assertThat(order.get("subtotal").asLong()).isEqualTo(30_000);
		assertThat(order.get("grandTotal").asLong()).isEqualTo(50_000);
		assertThat(order.get("bankTransfer").isNull()).isTrue();
		assertThat(order.get("history").get(0).get("event").asString()).isEqualTo("PLACED");
		assertThat(data.stock(coca)).isEqualTo(8);
		assertThat(data.stock(pepsi)).isEqualTo(9);
		assertThat(client.cart().json().get("itemCount").asInt()).isZero();
	}

	@Test
	void transferOrderHasQrAndDeadline() {
		client.add("coca", 2);

		JsonNode order = client.place("BANK_TRANSFER").assertStatus(201).json();

		JsonNode transfer = order.get("bankTransfer");
		assertThat(transfer.get("accountNumber").asString()).isEqualTo("257678859");
		assertThat(transfer.get("amount").asLong()).isEqualTo(40_000);
		assertThat(transfer.get("content").asString()).isEqualTo(order.get("code").asString());
		assertThat(transfer.get("qrPayload").asString()).startsWith("000201").contains(order.get("code").asString());
		assertThat(Instant.parse(transfer.get("dueAt").asString()))
			.isEqualTo(Instant.parse(order.get("createdAt").asString()).plus(Duration.ofHours(24)));
	}

	@Test
	void freeShippingForLargeOrder() {
		jdbc.update("update product set price = 150000 where id = ?", coca);
		client.add("coca", 2);

		assertThat(client.place("COD").assertStatus(201).json().get("grandTotal").asLong()).isEqualTo(300_000);
	}

	@Test
	void sameCartTokenCanOrderAgain() {
		client.add("coca", 1).placed("COD");
		String token = client.token();

		client.add("coca", 1).placed("COD");

		assertThat(client.token()).isEqualTo(token);
		assertThat(data.count("orders")).isEqualTo(2);
	}

	@Test
	void orderKeepsNameAndPriceWhenProductChanges() {
		UUID key = UUID.randomUUID();
		Map<String, Object> body = client.add("coca", 2).body(client.quoteId(), "COD", key);
		client.place(body).assertStatus(201);
		jdbc.update("update product set name = 'Tên mới', price = 99000, visible = false where id = ?", coca);

		JsonNode item = client.place(body).assertStatus(200).json().get("items").get(0);

		assertThat(item.get("name").asString()).isEqualTo("coca");
		assertThat(item.get("unitPrice").asLong()).isEqualTo(10_000);
		assertThat(item.get("slug").isNull()).isTrue();
	}

	// ---------------------------------------------------------------- gửi lại

	@Test
	void resendingReturnsTheSameOrder() {
		Map<String, Object> body = client.add("coca", 2).body(client.quoteId(), "COD", UUID.randomUUID());
		String code = client.place(body).assertStatus(201).json().get("code").asString();
		client.add("coca", 1);

		body.put("phone", "+84 90 123 4567");
		Response again = client.place(body).assertStatus(200);
		assertThat(again.json().get("code").asString()).isEqualTo(code);
		assertThat(newClient(PHONE).place(body).assertStatus(200).json().get("code").asString()).as("mất mã giỏ")
			.isEqualTo(code);

		assertThat(data.count("orders")).isEqualTo(1);
		assertThat(data.stock(coca)).isEqualTo(8);
		assertThat(client.cart().json().get("itemCount").asInt()).as("món thêm sau không bị mất").isEqualTo(1);
	}

	@Test
	void keyOfAnotherCustomerRevealsNothing() {
		Map<String, Object> body = client.add("coca", 2).body(client.quoteId(), "COD", UUID.randomUUID());
		client.place(body).assertStatus(201);

		body.put("phone", "0907654321");
		Response r = client.place(body).assertProblem(409, "ORDER_IDEMPOTENCY_CONFLICT");

		assertThat(r.body()).doesNotContain("Nguyễn", PHONE, "DH");
	}

	// ---------------------------------------------------------------- bị từ chối

	@Test
	void emptyOrExpiredCart() {
		Map<String, Object> body = client.body("a".repeat(64), "COD", UUID.randomUUID());
		client.place(body).assertProblem(422, "ORDER_CART_EMPTY");

		client.add("coca", 1);
		clock.advance(Duration.ofDays(31));
		client.place(body).assertProblem(422, "ORDER_CART_EMPTY");
	}

	@Test
	void anyChangeSinceCheckoutStopsTheOrder() {
		String quoteId = client.add("coca", 2).quoteId();
		Map<String, Object> body = client.body(quoteId, "COD", UUID.randomUUID());

		jdbc.update("update product set price = 12000 where id = ?", coca);
		client.place(body).assertProblem(409, "ORDER_QUOTE_CHANGED");
		assertNothingHappened();

		jdbc.update("update product set price = 10000 where id = ?", coca);
		jdbc.update("update inventory set quantity = 1 where product_id = ?", coca);
		client.place(body).assertProblem(409, "ORDER_CART_NOT_READY");
		jdbc.update("update inventory set quantity = 10 where product_id = ?", coca);
		jdbc.update("update category set visible = false");
		client.place(body).assertProblem(409, "ORDER_CART_NOT_READY");
		jdbc.update("update category set visible = true");
		assertNothingHappened();

		client.add("pepsi", 1);
		client.place(body).assertProblem(409, "ORDER_QUOTE_CHANGED");
		new HttpApi(env.getProperty("local.server.port")).loginAsAdmin()
			.delete("/api/admin/products/" + pepsi)
			.assertStatus(204);
		client.place(body).assertStatus(201);
	}

	@Test
	void fourthPendingOrderOfAPhoneIsRejected() {
		for (int i = 0; i < 3; i++) {
			newClient(PHONE).add("coca", 1).placed("COD");
		}
		OrderClient fourth = newClient(PHONE).add("coca", 1);

		Response r = fourth.place("COD").assertProblem(422, "ORDER_OPEN_LIMIT_REACHED");
		assertThat(r.json().get("detail").asString()).contains("3 đơn");
		newClient("0907654321").add("coca", 1).placed("COD");

		jdbc.update("update orders set status = 'CONFIRMED' where id = 1");
		fourth.placed("COD");
	}

	@Test
	void invalidFieldsAreReportedTogether() {
		Map<String, Object> body = client.add("coca", 1).body("x", "COD", UUID.randomUUID());
		body.put("idempotencyKey", "khong-phai-uuid");
		body.put("recipientName", "  ");
		body.put("phone", "0281234567");
		body.put("addressLine", "a\u0000b");
		body.put("ward", null);
		body.put("province", "x".repeat(101));
		body.put("note", "NUA_KY_TU");

		// Phải gửi dạng escape trong JSON: thư viện HTTP tự đổi nửa ký tự lẻ thành "?".
		Response r = client.send("POST", OrderClient.ORDERS,
				HttpApi.JSON.writeValueAsString(body).replace("NUA_KY_TU", "\\uD83D"))
			.assertProblem(400, "VALIDATION_FAILED");

		assertThat(r.errorFields()).containsExactlyInAnyOrder("quoteId", "idempotencyKey", "recipientName", "phone",
				"addressLine", "ward", "province", "note");
		body = client.body(client.quoteId(), "THE_TIN_DUNG", UUID.randomUUID());
		client.place(body).assertProblem(400, "MALFORMED_REQUEST");
		assertNothingHappened();
	}

}
