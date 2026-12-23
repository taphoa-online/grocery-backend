package com.grocery.product;

import com.grocery.support.Concurrently;
import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Cập nhật tồn kho (US5). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductStockIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	long id;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		ProductTestData data = new ProductTestData(jdbc);
		data.clear();
		id = data.product("coca", data.category("do-uong", null, true), true, 50);
	}

	Response setStock(Object quantity, long version) {
		return api.put("/api/admin/products/" + id + "/stock",
				"{\"quantity\":" + quantity + ",\"version\":" + version + "}");
	}

	int quantity() {
		return jdbc.queryForObject("select quantity from inventory where product_id = ?", Integer.class, id);
	}

	@Test
	void changesOnlyStock() {
		JsonNode before = api.get("/api/admin/products/" + id).json();

		JsonNode after = setStock(80, 0).assertStatus(200).json();

		assertThat(after.get("stock").get("quantity").asInt()).isEqualTo(80);
		assertThat(after.get("stock").get("version").asLong()).isEqualTo(1);
		for (String field : List.of("version", "updatedAt", "price", "name")) {
			assertThat(after.get(field)).as(field).isEqualTo(before.get(field));
		}
	}

	@Test
	void zeroStockIsShownAsOutOfStock() {
		setStock(0, 0).assertStatus(200);

		assertThat(api.get("/api/products/coca").assertStatus(200).json().get("inStock").asBoolean()).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = { "-1", "1.5", "1000001", "null", "\"abc\"" })
	void invalidQuantityKeepsOldNumber(String value) {
		assertThat(setStock(value, 0).status()).isEqualTo(400);
		assertThat(quantity()).isEqualTo(50);
	}

	@Test
	void missingVersion() {
		assertThat(api.put("/api/admin/products/" + id + "/stock", "{\"quantity\":1}")
			.assertProblem(400, "VALIDATION_FAILED")
			.errorFields()).containsExactly("version");
	}

	@Test
	void staleVersionDoesNotOverwrite() {
		setStock(80, 0).assertStatus(200);

		setStock(10, 0).assertProblem(409, "PRODUCT_STOCK_CONFLICT");
		assertThat(quantity()).isEqualTo(80);
	}

	@Test
	void unknownProduct() {
		id = 999;
		setStock(1, 0).assertProblem(404, "PRODUCT_NOT_FOUND");
	}

	@Test
	void onlyOneOfSimultaneousUpdatesWins() throws Exception {
		List<Response> responses = Concurrently
			.run(List.of(() -> setStock(1, 0), () -> setStock(2, 0), () -> setStock(3, 0), () -> setStock(4, 0)));

		assertThat(responses).filteredOn(r -> r.status() == 200).hasSize(1);
		responses.stream().filter(r -> r.status() != 200).forEach(r -> r.assertProblem(409, "PRODUCT_STOCK_CONFLICT"));
	}

}
