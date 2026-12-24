package com.grocery.cart;

import com.grocery.support.HttpApi.Response;
import com.grocery.support.MutableClock;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Khách vãng lai dùng giỏ hàng qua HTTP thật. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CartIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	CartTestData data;

	CartClient client;

	long category;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		category = data.products.category("do-uong", null, true);
		data.products.product("coca", category, true, 10);
		data.products.product("pepsi", category, true, 1_000);
		client = newClient();
	}

	@AfterEach
	void tearDown() {
		clock.reset();
	}

	CartClient newClient() {
		return new CartClient(env.getProperty("local.server.port"));
	}

	static List<String> slugs(Response r) {
		List<String> out = new ArrayList<>();
		r.assertStatus(200).json().get("items").forEach(i -> out.add(i.get("slug").asString()));
		return out;
	}

	static int quantity(Response r, String slug) {
		for (JsonNode item : r.assertStatus(200).json().get("items")) {
			if (item.get("slug").asString().equals(slug)) {
				return item.get("quantity").asInt();
			}
		}
		return 0;
	}

	// ---------------------------------------------------------------- xem

	@Test
	void visitorWithoutCartSeesEmptyCartAndNothingIsStored() {
		Response r = client.get().assertStatus(200);

		assertThat(r.json().get("items")).isEmpty();
		assertThat(r.json().get("subtotal").asLong()).isZero();
		assertThat(r.json().get("readyToCheckout").asBoolean()).isFalse();
		assertThat(r.json().get("expiresAt").isNull()).isTrue();
		assertThat(client.token()).isNull();
		assertThat(data.count("cart")).isZero();
	}

	// ---------------------------------------------------------------- thêm

	@Test
	void firstAddCreatesCartAndReturnsToken() {
		Instant before = clock.instant();
		Response r = client.add("coca", 2).assertStatus(200);

		assertThat(client.token()).matches("[A-Za-z0-9_-]{43}");
		assertThat(r.body()).as("mã giỏ chỉ ở header").doesNotContain(client.token());
		JsonNode item = r.json().get("items").get(0);
		assertThat(item.get("name").asString()).isEqualTo("coca");
		assertThat(item.get("unit").asString()).isEqualTo("gói");
		assertThat(item.get("imageUrl").isNull()).isTrue();
		assertThat(item.get("status").asString()).isEqualTo("AVAILABLE");
		assertThat(item.get("price").asLong()).isEqualTo(10_000);
		assertThat(item.get("previousPrice").isNull()).isTrue();
		assertThat(item.get("lineTotal").asLong()).isEqualTo(20_000);
		assertThat(r.json().get("itemCount").asInt()).isEqualTo(1);
		assertThat(r.json().get("totalQuantity").asInt()).isEqualTo(2);
		assertThat(r.json().get("subtotal").asLong()).isEqualTo(20_000);
		assertThat(r.json().get("readyToCheckout").asBoolean()).isTrue();
		assertThat(Instant.parse(r.json().get("expiresAt").asString()))
			.isBetween(before.plus(Duration.ofDays(30)), clock.instant().plus(Duration.ofDays(30)));
		assertThat(client.get().json()).isEqualTo(r.json());
	}

	@Test
	void laterAddsUseSameCartAndAccumulate() {
		client.add("coca", 2);
		String token = client.token();

		Response r = client.add("pepsi", 1);
		assertThat(r.raw().headers().firstValue(CartController.TOKEN_HEADER)).as("giỏ cũ thì không trả mã").isEmpty();
		r = client.add("coca", 3);

		assertThat(slugs(r)).as("giữ thứ tự thêm").containsExactly("coca", "pepsi");
		assertThat(quantity(r, "coca")).isEqualTo(5);
		assertThat(client.token()).isEqualTo(token);
		assertThat(data.count("cart")).isEqualTo(1);
	}

	@Test
	void sameKeyIsAddedOnceEvenAfterStockRunsOut() {
		UUID key = UUID.randomUUID();
		client.add("coca", 2, key);
		assertThat(quantity(client.add("coca", 2, key), "coca")).isEqualTo(2);

		data.setStock("coca", 0);
		assertThat(quantity(client.add("coca", 2, key), "coca")).isEqualTo(2);
		assertThat(quantity(client.add("pepsi", 1, key), "pepsi")).as("khoá tính riêng từng món").isEqualTo(1);
	}

	@Test
	void unknownOrHiddenProductIsNotFoundAndCreatesNoCart() {
		data.products.product("an", category, false, 10);
		data.products.product("danh-muc-an", data.products.category("an", null, false), true, 10);

		for (String slug : List.of("khong-co", "an", "danh-muc-an")) {
			client.add(slug, 1).assertProblem(404, "PRODUCT_NOT_FOUND");
		}
		assertThat(client.token()).isNull();
		assertThat(data.count("cart")).isZero();
	}

	@Test
	void overStockIsRejectedWithRemainingAndCartStaysTheSame() {
		client.add("coca", 8);

		Response r = client.add("coca", 3).assertProblem(422, "CART_STOCK_INSUFFICIENT");

		JsonNode error = r.json().get("errors").get(0);
		assertThat(error.get("field").asString()).isEqualTo("quantity");
		assertThat(error.get("reason").asString()).isEqualTo("MAX");
		assertThat(error.get("params").get("max").asInt()).isEqualTo(10);
		assertThat(quantity(client.get(), "coca")).isEqualTo(8);
	}

	@Test
	void rejectedFirstAddCreatesNoCart() {
		client.add("coca", 11).assertProblem(422, "CART_STOCK_INSUFFICIENT");

		assertThat(client.token()).isNull();
		assertThat(data.count("cart")).isZero();
	}

	@Test
	void quantityAndItemLimits() {
		client.add("pepsi", 99);
		Response r = client.add("pepsi", 1).assertProblem(422, "CART_QUANTITY_LIMIT_REACHED");
		assertThat(r.json().get("detail").asString()).isEqualTo("Mỗi món mua tối đa 99");
		assertThat(r.json().get("errors")).as("không lộ số tồn").isEmpty();

		for (int i = 1; i <= 49; i++) {
			data.products.product("mon-" + i, category, true, 5);
			client.add("mon-" + i, 1).assertStatus(200);
		}
		r = client.add("coca", 1).assertProblem(422, "CART_ITEM_LIMIT_REACHED");
		assertThat(r.json().get("detail").asString()).isEqualTo("Giỏ hàng có tối đa 50 món");
		assertThat(quantity(client.add("mon-1", 1), "mon-1")).as("giỏ đầy vẫn thêm được món đã có").isEqualTo(2);
	}

	@ParameterizedTest(name = "{0}={1} → {2}")
	@CsvSource(delimiter = '|', textBlock = """
			productSlug    | null                     | REQUIRED
			productSlug    | "Coca Cola"              | INVALID_FORMAT
			productSlug    | "coca\\u0000"            | INVALID_FORMAT
			quantity       | null                     | REQUIRED
			quantity       | 0                        | MIN
			quantity       | -1                       | MIN
			quantity       | 100                      | MAX
			quantity       | 1.5                      | INVALID_FORMAT
			quantity       | 99999999999999999        | MAX
			idempotencyKey | null                     | REQUIRED
			idempotencyKey | "1-2-3-4-5"              | INVALID_FORMAT
			""")
	void invalidInputIsReportedPerField(String field, String value, String reason) {
		String json = "{\"productSlug\":%s,\"quantity\":%s,\"idempotencyKey\":%s}".formatted(
				field.equals("productSlug") ? value : "\"coca\"", field.equals("quantity") ? value : "1",
				field.equals("idempotencyKey") ? value : "\"" + UUID.randomUUID() + "\"");

		Response r = client.send("POST", CartClient.ITEMS, json).assertProblem(400, "VALIDATION_FAILED");

		assertThat(r.errorFields()).containsExactly(field);
		assertThat(r.json().get("errors").get(0).get("reason").asString()).isEqualTo(reason);
	}

	// ---------------------------------------------------------------- sửa số lượng, bỏ món

	@Test
	void setQuantityReplacesInsteadOfAdding() {
		client.add("coca", 2);
		client.add("pepsi", 1);

		assertThat(quantity(client.set("coca", 7), "coca")).isEqualTo(7);
		assertThat(quantity(client.set("coca", 7), "coca")).as("gửi lại vẫn vậy").isEqualTo(7);
		Response r = client.set("coca", 1);
		assertThat(slugs(r)).containsExactly("coca", "pepsi");
		assertThat(r.json().get("totalQuantity").asInt()).isEqualTo(2);
	}

	/** Lần thêm bị quá giờ, khách sửa số rồi trình duyệt mới gửi lại: không được cộng thêm. */
	@Test
	void lateRetryAfterSetQuantityChangesNothing() {
		UUID key = UUID.randomUUID();
		client.add("coca", 2, key);
		client.set("coca", 5);

		assertThat(quantity(client.add("coca", 2, key), "coca")).isEqualTo(5);
	}

	@Test
	void setQuantityOverStockTellsRemainingAndChangesNothing() {
		client.add("coca", 2);

		Response r = client.set("coca", 11).assertProblem(422, "CART_STOCK_INSUFFICIENT");

		assertThat(r.json().get("errors").get(0).get("params").get("max").asInt()).isEqualTo(10);
		assertThat(quantity(client.get(), "coca")).isEqualTo(2);
		assertThat(quantity(client.set("coca", 10), "coca")).as("vừa đúng tồn").isEqualTo(10);
	}

	@Test
	void setQuantityErrorsInContractOrder() {
		newClient().set("coca", 1).assertProblem(404, "CART_ITEM_NOT_FOUND");
		client.add("coca", 2);
		client.set("pepsi", 1).assertProblem(404, "CART_ITEM_NOT_FOUND");
		client.set("khong-co", 1).assertProblem(404, "CART_ITEM_NOT_FOUND");
		jdbc.update("update product set visible = false");
		client.set("pepsi", 1).assertProblem(404, "CART_ITEM_NOT_FOUND");
		client.set("coca", 99).assertProblem(404, "PRODUCT_NOT_FOUND");
	}

	@ParameterizedTest
	@CsvSource({ "0, MIN", "100, MAX", "1.5, INVALID_FORMAT", "null, REQUIRED" })
	void setQuantityValidates(String value, String reason) {
		client.add("coca", 2);

		Response r = client.send("PUT", CartClient.ITEMS + "/coca", "{\"quantity\":" + value + "}")
			.assertProblem(400, "VALIDATION_FAILED");

		assertThat(r.errorFields()).containsExactly("quantity");
		assertThat(r.json().get("errors").get(0).get("reason").asString()).isEqualTo(reason);
	}

	@Test
	void removeIsRepeatableAndLastItemLeavesEmptyCart() {
		client.add("coca", 2);
		client.add("pepsi", 1);

		assertThat(slugs(client.remove("coca"))).containsExactly("pepsi");
		assertThat(slugs(client.remove("coca"))).containsExactly("pepsi");
		assertThat(slugs(client.remove("khong-co"))).containsExactly("pepsi");
		Response r = client.remove("pepsi");
		assertThat(slugs(r)).isEmpty();
		assertThat(r.json().get("expiresAt").isNull()).as("giỏ vẫn còn, chỉ là rỗng").isFalse();

		assertThat(quantity(client.add("coca", 1), "coca")).isEqualTo(1);
		assertThat(data.count("cart")).isEqualTo(1);
	}

	@Test
	void hiddenItemCanBeRemoved() {
		client.add("coca", 2);
		jdbc.update("update product set visible = false");

		assertThat(slugs(client.remove("coca"))).isEmpty();
	}

	@Test
	void removeWithoutCartCreatesNothing() {
		assertThat(slugs(client.remove("coca"))).isEmpty();
		assertThat(data.count("cart")).isZero();
	}

	// ---------------------------------------------------------------- hạn dùng

	@Test
	void setQuantityAndRemoveAlsoExtend() {
		client.add("coca", 1);
		clock.advance(Duration.ofDays(20));
		client.set("coca", 2);
		clock.advance(Duration.ofDays(20));
		client.remove("khong-co");
		clock.advance(Duration.ofDays(20));

		assertThat(quantity(client.get(), "coca")).isEqualTo(2);
	}

	@Test
	void changingCartExtendsItButViewingDoesNot() {
		client.add("coca", 1);
		clock.advance(Duration.ofDays(20));
		String expiresAt = client.get().json().get("expiresAt").asString();
		assertThat(client.get().json().get("expiresAt").asString()).isEqualTo(expiresAt);

		client.add("coca", 1);
		clock.advance(Duration.ofDays(20));

		assertThat(quantity(client.get(), "coca")).isEqualTo(2);
	}

	@Test
	void expiredCartIsEmptyAndNextAddStartsNewOne() {
		client.add("coca", 5);
		String old = client.token();
		clock.advance(Duration.ofDays(30));

		assertThat(slugs(client.get())).isEmpty();
		assertThat(quantity(client.add("coca", 1), "coca")).isEqualTo(1);
		assertThat(client.token()).isNotEqualTo(old);
	}

}
