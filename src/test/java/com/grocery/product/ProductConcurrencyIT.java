package com.grocery.product;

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

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Nhiều quản trị viên thao tác cùng lúc: chỉ nhận mã lỗi nghiệp vụ, không bao giờ 500, dữ liệu luôn đúng. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductConcurrencyIT {

	static final String PRODUCTS = "/api/admin/products";

	static final String CATEGORIES = "/api/admin/categories";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	HttpApi api;

	ProductTestData data;

	long category;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new ProductTestData(jdbc);
		data.clear();
		category = data.category("do-uong", null, true);
	}

	Callable<Response> create(String name) {
		return () -> api.post(PRODUCTS,
				"{\"name\":\"" + name + "\",\"categoryId\":" + category + ",\"unit\":\"lon\",\"price\":1000}");
	}

	Callable<Response> deleteCategory() {
		return () -> api.delete(CATEGORIES + "/" + category);
	}

	@Test
	void sameNameIsCreatedOnce() throws Exception {
		List<Response> responses = Concurrently.run(IntStream.range(0, 6).mapToObj(i -> create("Coca")).toList());

		assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
		responses.stream().filter(r -> r.status() != 201).forEach(r -> r.assertProblem(409, "PRODUCT_NAME_DUPLICATED"));
	}

	@Test
	void differentNamesGetDistinctSkusAndSlugs() throws Exception {
		List<Response> responses = Concurrently
			.run(List.of(create("Trà xanh"), create("Trà-xanh"), create("Trà_xanh"), create("Trà.xanh")));

		Set<String> skus = new HashSet<>();
		Set<String> slugs = new HashSet<>();
		responses.forEach(r -> {
			r.assertStatus(201);
			skus.add(r.json().get("sku").asString());
			slugs.add(r.json().get("slug").asString());
		});
		assertThat(skus).hasSize(4);
		assertThat(slugs).containsExactlyInAnyOrder("tra-xanh", "tra-xanh-2", "tra-xanh-3", "tra-xanh-4");
	}

	@RepeatedTest(5)
	void deletingCategoryWhileCreatingProductInIt() throws Exception {
		List<Response> responses = Concurrently.run(List.of(deleteCategory(), create("Coca")));

		assertExactlyOneWins(responses.get(0), responses.get(1), 201);
	}

	@RepeatedTest(5)
	void deletingCategoryWhileMovingProductIntoIt() throws Exception {
		long product = data.product("coca", data.category("gia-vi", null, true), true, 1);
		String body = "{\"name\":\"coca\",\"categoryId\":" + category
				+ ",\"unit\":\"lon\",\"sku\":\"COCA\",\"price\":1000,\"visible\":true,\"version\":0}";

		List<Response> responses = Concurrently
			.run(List.of(deleteCategory(), () -> api.put(PRODUCTS + "/" + product, body)));

		assertExactlyOneWins(responses.get(0), responses.get(1), 200);
	}

	/**
	 * Dựng đúng tình huống khó: sản phẩm đã chèn nhưng chưa commit khi có người xoá danh mục. Xoá phải chờ rồi
	 * báo "đang được sử dụng", không phải lỗi 500 do khoá ngoại.
	 */
	@Test
	void deletingCategoryWaitsForUncommittedProduct() {
		CompletableFuture<Response> deletion = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.queryForObject("select id from category where id = ? for key share", Long.class, category);
			data.product("coca", category, true, 1);
			CompletableFuture<Response> pending = CompletableFuture
				.supplyAsync(() -> api.delete(CATEGORIES + "/" + category));
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("xoá phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		deletion.orTimeout(30, TimeUnit.SECONDS).join().assertProblem(409, "CATEGORY_IN_USE");
		assertThat(data.count()).isEqualTo(1);
	}

	private void assertExactlyOneWins(Response deletion, Response write, int writeSuccess) {
		if (deletion.status() == 204) {
			write.assertProblem(422, "PRODUCT_CATEGORY_NOT_FOUND");
		}
		else {
			deletion.assertProblem(409, "CATEGORY_IN_USE");
			write.assertStatus(writeSuccess);
		}
	}

}
