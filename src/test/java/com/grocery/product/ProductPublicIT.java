package com.grocery.product;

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

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** API công khai sản phẩm qua HTTP thật, không đăng nhập (US2, SC-002). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductPublicIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	ProductTestData data;

	long drinks;

	long soda;

	/** Đồ uống (hiện) { Nước ngọt (hiện), Bia (ẩn) }; mỗi danh mục có sản phẩm. */
	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port"));
		data = new ProductTestData(jdbc);
		data.clear();
		drinks = data.category("do-uong", null, true);
		soda = data.category("nuoc-ngot", drinks, true);
		long beer = data.category("bia", drinks, false);
		data.product("nuoc-suoi", drinks, true, 5);
		data.product("coca", soda, true, 1);
		data.product("pepsi", soda, true, 0);
		data.product("fanta-an", soda, false, 9);
		data.product("tiger", beer, true, 9);
	}

	Response list(String slug) {
		return api.get("/api/categories/" + slug + "/products").assertStatus(200);
	}

	static List<String> slugs(Response page) {
		List<String> out = new ArrayList<>();
		page.json().get("items").forEach(n -> out.add(n.get("slug").asString()));
		return out;
	}

	static List<String> fields(JsonNode node) {
		return List.copyOf(node.propertyNames());
	}

	@Test
	void childCategoryShowsOnlyVisibleProducts() {
		Response r = list("nuoc-ngot");

		assertThat(slugs(r)).containsExactly("pepsi", "coca");
		assertThat(r.json().get("totalItems").asLong()).isEqualTo(2);
	}

	@Test
	void rootCategoryIncludesVisibleChildrenOnly() {
		assertThat(slugs(list("do-uong"))).containsExactly("pepsi", "coca", "nuoc-suoi");
	}

	@Test
	void outOfStockIsShownWithoutQuantityOrAdminFields() {
		JsonNode pepsi = list("nuoc-ngot").json().get("items").get(0);

		assertThat(pepsi.get("inStock").asBoolean()).isFalse();
		assertThat(pepsi.get("imageUrl").isNull()).isTrue();
		assertThat(fields(pepsi)).containsExactlyInAnyOrder("name", "slug", "unit", "brand", "price", "inStock",
				"imageUrl");
	}

	@Test
	void detailHasCategoryPath() {
		JsonNode coca = api.get("/api/products/coca").assertStatus(200).json();

		assertThat(coca.get("price").asLong()).isEqualTo(10_000);
		assertThat(coca.get("inStock").asBoolean()).isTrue();
		assertThat(coca.get("images").isEmpty()).isTrue();
		assertThat(coca.get("category").get("slug").asString()).isEqualTo("nuoc-ngot");
		assertThat(coca.get("category").get("parent").get("slug").asString()).isEqualTo("do-uong");
		assertThat(fields(coca)).containsExactlyInAnyOrder("name", "slug", "description", "unit", "brand", "price",
				"inStock", "images", "category");
		assertThat(api.get("/api/products/nuoc-suoi").json().get("category").get("parent").isNull()).isTrue();
	}

	/** Không tồn tại, bị ẩn, danh mục ẩn: khách không phân biệt được. */
	@ParameterizedTest
	@ValueSource(strings = { "khong-co", "fanta-an", "tiger" })
	void invisibleProductsLookLikeMissingOnes(String slug) {
		Response r = api.get("/api/products/" + slug).assertProblem(404, "PRODUCT_NOT_FOUND");

		assertThat(r.json().get("detail").asString()).isEqualTo("Không tìm thấy sản phẩm");
		assertThat(r.json().get("errors").isEmpty()).isTrue();
	}

	@Test
	void hidingRootHidesEverythingBelow() {
		jdbc.update("update category set visible = false where id = ?", drinks);

		api.get("/api/products/coca").assertProblem(404, "PRODUCT_NOT_FOUND");
		api.get("/api/categories/nuoc-ngot/products").assertProblem(404, "CATEGORY_NOT_FOUND");
	}

	@ParameterizedTest
	@ValueSource(strings = { "khong-co", "bia" })
	void unknownOrHiddenCategory(String slug) {
		api.get("/api/categories/" + slug + "/products").assertProblem(404, "CATEGORY_NOT_FOUND");
	}

	@Test
	void emptyCategoryAndPageBeyondLastAreNotErrors() {
		data.category("gia-vi", null, true);

		Response empty = list("gia-vi");
		assertThat(slugs(empty)).isEmpty();
		assertThat(empty.json().get("totalPages").asLong()).isZero();
		assertThat(slugs(api.get("/api/categories/do-uong/products?page=9").assertStatus(200))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "page=0", "size=101", "page=x" })
	void invalidPaging(String query) {
		assertThat(api.get("/api/categories/do-uong/products?" + query)
			.assertProblem(400, "VALIDATION_FAILED")
			.errorFields()).containsExactly(query.substring(0, query.indexOf('=')));
	}

	@Test
	void adminChangesShowUpOnNextRead() {
		HttpApi admin = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		admin.post("/api/admin/products",
				"{\"name\":\"Trà xanh\",\"categoryId\":" + soda + ",\"unit\":\"chai\",\"price\":12000,\"stock\":3}")
			.assertStatus(201);

		assertThat(slugs(list("nuoc-ngot"))).containsExactly("tra-xanh", "pepsi", "coca");
	}

}
