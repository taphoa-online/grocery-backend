package com.grocery.order;

import com.grocery.support.Concurrently;
import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Bấm nhiều lần, nhiều khách tranh hàng, CMS sửa cùng lúc: không bán quá, không hai đơn, không lỗi 500. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderConcurrencyIT {

	private static final String PHONE = "0901234567";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	OrderTestData data;

	long coca;

	long pepsi;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 100);
		pepsi = data.products.product("pepsi", category, true, 100);
	}

	private OrderClient newClient(int n) {
		return new OrderClient(env.getProperty("local.server.port"), "09%08d".formatted(n));
	}

	private static List<Callable<Response>> times(int n, IntFunction<Response> call) {
		return IntStream.range(0, n).<Callable<Response>>mapToObj(i -> () -> call.apply(i)).toList();
	}

	private static long count(List<Response> responses, int status) {
		return responses.stream().filter(r -> r.status() == status).count();
	}

	@RepeatedTest(3)
	void doubleClickCreatesOneOrder() throws Exception {
		OrderClient client = newClient(1).add("coca", 2);
		Map<String, Object> body = client.body(client.quoteId(), "COD", UUID.randomUUID());

		List<Response> responses = Concurrently.run(times(6, i -> client.place(body)));

		assertThat(count(responses, 201)).isEqualTo(1);
		assertThat(count(responses, 200)).isEqualTo(5);
		assertThat(responses).extracting(r -> r.json().get("code").asString()).containsOnly(
				responses.getFirst().json().get("code").asString());
		assertThat(data.stock(coca)).isEqualTo(98);
	}

	/** Cùng khoá gửi lại từ các giỏ khác nhau: khoá giỏ không xếp hàng được, ràng buộc UNIQUE phải lo. */
	@RepeatedTest(3)
	void sameKeyFromDifferentCartsCreatesOneOrder() throws Exception {
		UUID key = UUID.randomUUID();
		List<OrderClient> clients = IntStream.range(0, 4).mapToObj(i -> newClient(1).add("coca", 1)).toList();
		List<Map<String, Object>> bodies = clients.stream().map(c -> c.body(c.quoteId(), "COD", key)).toList();

		List<Response> responses = Concurrently.run(times(4, i -> clients.get(i).place(bodies.get(i))));

		assertThat(count(responses, 201)).isEqualTo(1);
		assertThat(count(responses, 200)).isEqualTo(3);
		assertThat(data.count("orders")).isEqualTo(1);
		assertThat(data.stock(coca)).isEqualTo(99);
	}

	@Test
	void manyCustomersFightForTheLastUnits() throws Exception {
		jdbc.update("update inventory set quantity = 5 where product_id = ?", coca);
		List<OrderClient> clients = IntStream.range(0, 20).mapToObj(i -> newClient(i).add("coca", 1)).toList();
		List<Map<String, Object>> bodies = clients.stream()
			.map(c -> c.body(c.quoteId(), "COD", UUID.randomUUID()))
			.toList();

		List<Response> responses = Concurrently.run(times(20, i -> clients.get(i).place(bodies.get(i))));

		assertThat(count(responses, 201)).isEqualTo(5);
		responses.stream().filter(r -> r.status() != 201).forEach(r -> r.assertProblem(409, "ORDER_CART_NOT_READY"));
		assertThat(data.stock(coca)).isZero();
		assertThat(data.count("orders")).isEqualTo(5);
	}

	@RepeatedTest(3)
	void cartsInOppositeOrderNeverDeadlock() throws Exception {
		List<OrderClient> clients = IntStream.range(0, 10)
			.mapToObj(i -> i % 2 == 0 ? newClient(i).add("coca", 1).add("pepsi", 1)
					: newClient(i).add("pepsi", 1).add("coca", 1))
			.toList();
		List<Map<String, Object>> bodies = clients.stream()
			.map(c -> c.body(c.quoteId(), "COD", UUID.randomUUID()))
			.toList();

		Concurrently.run(times(10, i -> clients.get(i).place(bodies.get(i)))).forEach(r -> r.assertStatus(201));

		assertThat(data.stock(coca)).isEqualTo(90);
		assertThat(data.stock(pepsi)).isEqualTo(90);
	}

	/** Xoá sản phẩm đúng lúc khách đặt: hoặc có đơn, hoặc sản phẩm mất; không bao giờ cả hai, không bao giờ 500. */
	@RepeatedTest(5)
	void deletingProductWhileOrdering() throws Exception {
		HttpApi cms = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		OrderClient client = newClient(1).add("coca", 1);
		Map<String, Object> body = client.body(client.quoteId(), "COD", UUID.randomUUID());

		List<Response> r = Concurrently
			.run(List.of(() -> client.place(body), () -> cms.delete("/api/admin/products/" + coca)));

		if (r.getFirst().status() == 201) {
			r.getLast().assertProblem(409, "PRODUCT_IN_USE");
		}
		else {
			r.getFirst().assertProblem(422, "ORDER_CART_EMPTY");
			r.getLast().assertStatus(204);
		}
	}

	/** Món thêm đúng lúc đặt: hoặc nằm trong giỏ sau khi đặt, hoặc làm đơn dừng lại; không bị xoá mất. */
	@RepeatedTest(5)
	void itemAddedWhileOrderingIsNotLost() throws Exception {
		OrderClient client = newClient(1).add("coca", 1);
		Map<String, Object> body = client.body(client.quoteId(), "COD", UUID.randomUUID());
		List<Callable<Response>> calls = new ArrayList<>();
		calls.add(() -> client.place(body));
		calls.add(() -> client.add("pepsi", 1).cart());

		Response placed = Concurrently.run(calls).getFirst();

		if (placed.status() != 201) {
			placed.assertProblem(409, "ORDER_QUOTE_CHANGED");
		}
		assertThat(client.cart().json().get("itemCount").asInt()).isEqualTo(placed.status() == 201 ? 1 : 2);
	}

}
