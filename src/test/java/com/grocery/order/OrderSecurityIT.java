package com.grocery.order;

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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Thông tin người mua không lộ qua log, bộ nhớ đệm, trường thừa hay đường dẫn quên khoá. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class OrderSecurityIT {

	private static final String PHONE = "0901234567";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	OrderTestData data;

	OrderClient client;

	long coca;

	long pepsi;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		pepsi = data.products.product("pepsi", category, true, 10);
		client = newClient(PHONE);
	}

	private OrderClient newClient(String phone) {
		return new OrderClient(env.getProperty("local.server.port"), phone);
	}

	@Test
	void personalDataAndCartTokenAreNeverLogged(CapturedOutput output) {
		Map<String, Object> body = client.add("coca", 2).body(client.quoteId(), "COD", UUID.randomUUID());
		body.put("note", "Gọi trước khi giao");
		String code = client.place(body).assertStatus(201).json().get("code").asString();
		client.place(body).assertStatus(200);
		client.lookup(code);
		newClient("0907654321").lookup(code);
		client.cancel(code);
		body.put("province", "");
		client.place(body).assertProblem(400, "VALIDATION_FAILED");
		body.put("paymentMethod", "SAI");
		client.place(body).assertProblem(400, "MALFORMED_REQUEST");

		assertThat(output).contains("order.placed", "order.changed", code)
			.doesNotContain("Nguyễn Văn Khách", PHONE, "0907654321", "Lê Lợi", "Bến Thành", "Hồ Chí Minh",
					"Gọi trước khi giao", client.token());
	}

	@Test
	void responseHasNoInternalData() {
		String body = client.add("coca", 2).place("COD").assertStatus(201).body();

		assertThat(body).doesNotContain("\"id\"", "sku", "COCA", "version", "adminName", "actor", "idempotencyKey");
	}

	@Test
	void nothingIsCached() {
		client.add("coca", 1);
		var checkout = client.checkout();
		var placed = client.place("COD").assertStatus(201);
		String code = placed.json().get("code").asString();
		for (var r : List.of(checkout, placed, client.lookup(code), client.cancel(code), client.lookup("sai"))) {
			assertThat(r.raw().headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		}
	}

	@Test
	void onlyDeclaredPathsAreOpen() {
		HttpApi anonymous = new HttpApi(env.getProperty("local.server.port"));
		String code = client.add("coca", 1).placed("COD");

		anonymous.get("/api/orders").assertProblem(401, "AUTH_REQUIRED");
		anonymous.get("/api/orders/" + code).assertProblem(401, "AUTH_REQUIRED");
		anonymous.get("/api/orders/" + code + "/lookup").assertProblem(401, "AUTH_REQUIRED");
		anonymous.post("/api/orders/" + code + "/khac", "{}").assertProblem(401, "AUTH_REQUIRED");
		anonymous.delete("/api/orders/" + code).assertProblem(401, "AUTH_REQUIRED");
		anonymous.post("/api/checkout", "{}").assertProblem(401, "AUTH_REQUIRED");
		anonymous.get("/api/admin/orders").assertProblem(401, "AUTH_REQUIRED");
	}

}
