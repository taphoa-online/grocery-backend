package com.grocery.cart;

import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Mã giỏ là chìa khoá duy nhất: không đoán được, không lộ, không mở nhầm giỏ người khác. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class CartSecurityIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	CartTestData data;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		data.products.product("coca", data.products.category("do-uong", null, true), true, 10);
	}

	CartClient newClient() {
		return new CartClient(env.getProperty("local.server.port"));
	}

	@Test
	void eachVisitorHasOwnCart() {
		CartClient a = newClient();
		CartClient b = newClient();
		a.add("coca", 2);
		b.add("coca", 5);

		assertThat(a.token()).isNotEqualTo(b.token());
		assertThat(CartIT.quantity(a.get(), "coca")).isEqualTo(2);
		assertThat(CartIT.quantity(b.get(), "coca")).isEqualTo(5);
	}

	@Test
	void othersCannotChangeMyCart() {
		CartClient a = newClient();
		a.add("coca", 2);
		CartClient b = newClient();
		b.add("coca", 5);

		b.set("coca", 9).assertStatus(200);
		b.remove("coca").assertStatus(200);
		newClient().withToken("A".repeat(43)).set("coca", 9).assertProblem(404, "CART_ITEM_NOT_FOUND");

		assertThat(CartIT.quantity(a.get(), "coca")).isEqualTo(2);
	}

	@Test
	void wrongTokenSeesNothing() {
		CartClient owner = newClient();
		owner.add("coca", 2);
		String token = owner.token();
		String tampered = (token.charAt(0) == 'A' ? 'B' : 'A') + token.substring(1);
		String stolenHash = jdbc.queryForObject("select token_hash from cart", String.class);

		for (String wrong : List.of(tampered, stolenHash, "' or 1=1 --", "x")) {
			assertThat(CartIT.slugs(newClient().withToken(wrong).get())).as(wrong).isEmpty();
		}
	}

	/** Kẻ gian không gài được mã do mình chọn vào trình duyệt khách rồi xem giỏ của họ. */
	@Test
	void unknownTokenIsNeverAdopted() {
		String planted = "A".repeat(43);
		CartClient client = newClient().withToken(planted);

		client.add("coca", 1).assertStatus(200);

		assertThat(client.token()).isNotEqualTo(planted);
		assertThat(CartIT.slugs(newClient().withToken(planted).get())).isEmpty();
	}

	@Test
	void tokenIsNeverLoggedAndOnlyItsHashIsStored(CapturedOutput output) {
		CartClient client = newClient();
		client.add("coca", 1);
		client.add("coca", 1);
		client.add("coca", 9).assertProblem(422, "CART_STOCK_INSUFFICIENT");
		client.send("POST", CartClient.ITEMS, "{").assertProblem(400, "MALFORMED_REQUEST");
		client.set("coca", 2);
		client.remove("coca");
		client.get();

		String hash = jdbc.queryForObject("select token_hash from cart", String.class);
		assertThat(hash).isNotEqualTo(client.token());
		assertThat(output).contains("cart.created", "cart.item.added", "cart.item.updated", "cart.item.removed").doesNotContain(client.token(), hash);
	}

	@Test
	void onlyDeclaredPathsAreOpen() {
		HttpApi anonymous = new HttpApi(env.getProperty("local.server.port"));
		anonymous.get("/api/cart/khac").assertProblem(401, "AUTH_REQUIRED");
		anonymous.get("/api/cart/items").assertProblem(401, "AUTH_REQUIRED");
		anonymous.delete("/api/cart").assertProblem(401, "AUTH_REQUIRED");
		anonymous.put("/api/cart/items/coca/khac", "{}").assertProblem(401, "AUTH_REQUIRED");
		anonymous.post("/api/cart", "{}").assertProblem(401, "AUTH_REQUIRED");
	}

	@Test
	void cartIsNeverCached() {
		CartClient client = newClient();
		for (var r : List.of(client.get(), client.add("coca", 1), client.add("khong-co", 1))) {
			assertThat(r.raw().headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		}
	}

}
