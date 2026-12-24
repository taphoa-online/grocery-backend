package com.grocery.cart;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Nhiều tab, bấm liên tục, và CMS xoá sản phẩm cùng lúc: không mất lượt thêm, không vượt giới hạn, không 500. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CartConcurrencyIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	CartTestData data;

	CartClient client;

	HttpApi cms;

	long category;

	long coca;

	@BeforeEach
	void setUp() {
		String port = env.getProperty("local.server.port");
		data = new CartTestData(jdbc);
		data.clear();
		category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 1_000);
		data.products.product("pepsi", category, true, 1_000);
		client = new CartClient(port);
		client.add("pepsi", 1).assertStatus(200);
		cms = new HttpApi(port).loginAsAdmin();
	}

	private static List<Callable<Response>> times(int n, java.util.function.IntFunction<Response> call) {
		return IntStream.range(0, n).<Callable<Response>>mapToObj(i -> () -> call.apply(i)).toList();
	}

	@Test
	void everyParallelAddCounts() throws Exception {
		Concurrently.run(times(8, i -> client.add("coca", 1))).forEach(r -> r.assertStatus(200));

		assertThat(CartIT.quantity(client.get(), "coca")).isEqualTo(8);
	}

	@Test
	void doubleClickCountsOnce() throws Exception {
		UUID key = UUID.randomUUID();
		Concurrently.run(times(6, i -> client.add("coca", 2, key))).forEach(r -> r.assertStatus(200));

		assertThat(CartIT.quantity(client.get(), "coca")).isEqualTo(2);
	}

	@Test
	void limitsHoldUnderParallelAdds() throws Exception {
		client.set("pepsi", 97).assertStatus(200);
		List<Response> more = Concurrently.run(times(6, i -> client.add("pepsi", 1)));
		assertThat(more).filteredOn(r -> r.status() == 200).hasSize(2);
		assertThat(CartIT.quantity(client.get(), "pepsi")).isEqualTo(99);

		IntStream.range(0, 54).forEach(i -> data.products.product("mon-" + i, category, true, 5));
		IntStream.range(0, 48).forEach(i -> client.add("mon-" + i, 1).assertStatus(200));
		List<Response> last = Concurrently.run(times(6, i -> client.add("mon-" + (48 + i), 1)));
		assertThat(last).filteredOn(r -> r.status() == 200).hasSize(1);
		last.stream().filter(r -> r.status() != 200).forEach(r -> r.assertProblem(422, "CART_ITEM_LIMIT_REACHED"));
		assertThat(data.count("cart_item")).isEqualTo(50);
	}

	@RepeatedTest(5)
	void deletingProductWhileManyCustomersAddIt() throws Exception {
		String port = env.getProperty("local.server.port");
		List<Response> responses = Concurrently.run(List.of(() -> cms.delete("/api/admin/products/" + coca),
				() -> client.add("coca", 1), () -> client.add("coca", 1), () -> new CartClient(port).add("coca", 1),
				() -> new CartClient(port).add("coca", 1)));

		responses.getFirst().assertStatus(204);
		responses.stream().skip(1).filter(r -> r.status() != 200).forEach(r -> r.assertProblem(404, "PRODUCT_NOT_FOUND"));
		assertThat(CartIT.slugs(client.get())).containsExactly("pepsi");
	}

	@RepeatedTest(5)
	void deletingProductWhileCustomerChangesIt() throws Exception {
		client.add("coca", 1).assertStatus(200);

		List<Response> responses = Concurrently.run(List.of(() -> cms.delete("/api/admin/products/" + coca),
				() -> client.set("coca", 3), () -> client.remove("coca"), () -> client.set("coca", 4)));

		responses.getFirst().assertStatus(204);
		assertThat(responses).extracting(Response::status).allMatch(s -> s == 200 || s == 204 || s == 404);
		assertThat(CartIT.slugs(client.get())).containsExactly("pepsi");
	}

	/** Dựng đúng tình huống khó: sản phẩm đã xoá nhưng chưa commit khi khách thêm. Phải chờ rồi báo không tìm thấy. */
	@Test
	void addWaitsForUncommittedProductDeletion() {
		CompletableFuture<Response> add = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.update("delete from product where id = ?", coca);
			CompletableFuture<Response> pending = CompletableFuture.supplyAsync(() -> client.add("coca", 1));
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		add.orTimeout(30, TimeUnit.SECONDS).join().assertProblem(404, "PRODUCT_NOT_FOUND");
	}

}
