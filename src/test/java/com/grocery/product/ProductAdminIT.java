package com.grocery.product;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** API quản trị sản phẩm qua HTTP thật (docs/api/products.md). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductAdminIT {

	static final String BASE = "/api/admin/products";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	ProductTestData data;

	long drinks;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new ProductTestData(jdbc);
		data.clear();
		drinks = data.category("do-uong", null, true);
	}

	// ---------------------------------------------------------------- tiện ích

	/** Body hợp lệ tối thiểu; ghi đè / thêm trường bằng cặp khoá–giá trị. */
	Map<String, Object> body(String name, Object... overrides) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("name", name);
		body.put("categoryId", drinks);
		body.put("unit", "lon");
		body.put("price", 10_000);
		for (int i = 0; i < overrides.length; i += 2) {
			body.put((String) overrides[i], overrides[i + 1]);
		}
		return body;
	}

	Response create(String name, Object... overrides) {
		return api.post(BASE, HttpApi.JSON.writeValueAsString(body(name, overrides)));
	}

	Response list(String query) {
		return api.get(BASE + query).assertStatus(200);
	}

	static List<String> slugs(Response page) {
		List<String> out = new ArrayList<>();
		page.json().get("items").forEach(n -> out.add(n.get("slug").asString()));
		return out;
	}

	static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	// ================================================================ US1 — tạo và xem

	@Nested
	class Create {

		@Test
		void fillsDefaultsAndGeneratesSkuAndSlug() {
			Response r = create("  Coca-Cola   lon 330ml ", "stock", 50, "brand", " Coca-Cola ", "barcode",
					"8935049500000")
				.assertStatus(201);

			JsonNode p = r.json();
			assertThat(r.raw().headers().firstValue("Location")).contains(BASE + "/" + p.get("id").asLong());
			assertThat(p.get("name").asString()).isEqualTo("Coca-Cola lon 330ml");
			assertThat(p.get("slug").asString()).isEqualTo("coca-cola-lon-330ml");
			assertThat(p.get("sku").asString()).isEqualTo("SP000001");
			assertThat(p.get("barcode").asString()).isEqualTo("8935049500000");
			assertThat(p.get("brand").asString()).isEqualTo("Coca-Cola");
			assertThat(p.get("price").asLong()).isEqualTo(10_000);
			assertThat(p.get("visible").asBoolean()).isTrue();
			assertThat(p.get("version").asLong()).isZero();
			assertThat(p.get("description").isNull()).isTrue();
			assertThat(p.get("categoryId").asLong()).isEqualTo(drinks);
			assertThat(p.get("categoryName").asString()).isEqualTo("do-uong");
			assertThat(p.get("stock").get("quantity").asInt()).isEqualTo(50);
			assertThat(p.get("stock").get("version").asLong()).isZero();
			assertThat(p.get("createdAt").asString()).endsWith("Z");
			assertThat(api.get(BASE + "/" + p.get("id").asLong()).assertStatus(200).json()).isEqualTo(p);
		}

		@Test
		void stockDefaultsToZeroAndCanStartHidden() {
			JsonNode p = create("Pepsi", "visible", false).assertStatus(201).json();

			assertThat(p.get("stock").get("quantity").asInt()).isZero();
			assertThat(p.get("visible").asBoolean()).isFalse();
		}

		@Test
		void generatedSkuSkipsManuallyEnteredOne() {
			create("A", "sku", "sp000001").assertStatus(201);

			assertThat(create("B").assertStatus(201).json().get("sku").asString()).isEqualTo("SP000002");
		}

		@Test
		void sameSlugBaseGetsSuffixAndEmojiNameFallsBack() {
			create("Trà xanh").assertStatus(201);

			assertThat(create("Trà-xanh").assertStatus(201).json().get("slug").asString()).isEqualTo("tra-xanh-2");
			assertThat(create("🥬").assertStatus(201).json().get("slug").asString()).isEqualTo("san-pham");
		}

		@Test
		void eachKindOfDuplicateHasItsOwnCode() {
			create("Coca", "sku", "C-1", "barcode", "12345678").assertStatus(201);

			create("  cOCA ").assertProblem(409, "PRODUCT_NAME_DUPLICATED");
			create("Khác", "sku", "c-1").assertProblem(409, "PRODUCT_SKU_DUPLICATED");
			create("Khác", "barcode", "12345678").assertProblem(409, "PRODUCT_BARCODE_DUPLICATED");
			assertThat(data.count()).isEqualTo(1);
		}

		@Test
		void manyProductsWithoutBarcode() {
			create("A", "barcode", "").assertStatus(201);
			create("B", "barcode", "  ").assertStatus(201);
			create("C").assertStatus(201);
		}

		@Test
		void unknownCategory() {
			create("Coca", "categoryId", 999).assertProblem(422, "PRODUCT_CATEGORY_NOT_FOUND");
			assertThat(data.count()).isZero();
		}

		@ParameterizedTest
		@CsvSource({ "price,0", "price,-1", "price,10000.5", "price,1000000001", "price,1e400", "stock,-1", "stock,1.5",
				"stock,1000001" })
		void invalidNumberIsReportedOnItsField(String field, String value) {
			String json = HttpApi.JSON.writeValueAsString(body("Coca", field, 1))
				.replace("\"" + field + "\":1", "\"" + field + "\":" + value);

			assertThat(api.post(BASE, json).assertProblem(400, "VALIDATION_FAILED").errorFields()).containsOnly(field);
			assertThat(data.count()).isZero();
		}

		@Test
		void boundaryNumbersAreAccepted() {
			create("Rẻ nhất", "price", 1, "stock", 0).assertStatus(201);
			create("Đắt nhất", "price", 1_000_000_000, "stock", 1_000_000).assertStatus(201);
		}

		@Test
		void invalidTextFieldsAreAllReported() {
			Response r = create("   ", "unit", "", "sku", "có dấu", "barcode", "123", "brand", "b".repeat(101),
					"description", "d".repeat(5001));

			assertThat(r.assertProblem(400, "VALIDATION_FAILED").errorFields()).containsExactlyInAnyOrder("name", "unit",
					"sku", "barcode", "brand", "description");
		}

		@Test
		void missingRequiredFields() {
			assertThat(api.post(BASE, "{}").assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactlyInAnyOrder("name", "categoryId", "unit", "price");
		}

		@Test
		void longestTextFieldsFitInDatabase() {
			create("İ".repeat(200), "unit", "u".repeat(30), "brand", "b".repeat(100), "description", "d".repeat(5000),
					"sku", "S".repeat(50))
				.assertStatus(201);
		}

	}

	@Nested
	class View {

		@Test
		void unknownOrMalformedId() {
			api.get(BASE + "/999").assertProblem(404, "PRODUCT_NOT_FOUND");
			api.get(BASE + "/abc").assertProblem(400, "VALIDATION_FAILED");
		}

		@Test
		void newestFirstWithPaging() {
			data.product("a", drinks, true, 1);
			data.product("b", drinks, false, 0);
			data.product("c", drinks, true, 1);

			Response first = list("?size=2");
			assertThat(slugs(first)).containsExactly("c", "b");
			assertThat(first.json().get("page").asInt()).isEqualTo(1);
			assertThat(first.json().get("size").asInt()).isEqualTo(2);
			assertThat(first.json().get("totalItems").asLong()).isEqualTo(3);
			assertThat(first.json().get("totalPages").asLong()).isEqualTo(2);
			assertThat(first.json().get("items").get(0).has("description")).isFalse();
			assertThat(first.json().get("items").get(0).get("stock").get("quantity").asInt()).isEqualTo(1);

			assertThat(slugs(list("?size=2&page=2"))).containsExactly("a");
			Response beyond = list("?size=2&page=100000");
			assertThat(slugs(beyond)).isEmpty();
			assertThat(beyond.json().get("totalItems").asLong()).isEqualTo(3);
		}

		@Test
		void filtersByCategoryIncludingHiddenChildrenAndByVisibility() {
			long beer = data.category("bia", drinks, false);
			long spice = data.category("gia-vi", null, true);
			data.product("coca", drinks, true, 1);
			data.product("tiger", beer, false, 1);
			data.product("muoi", spice, true, 1);

			assertThat(slugs(list("?categoryId=" + drinks))).containsExactly("tiger", "coca");
			assertThat(slugs(list("?categoryId=" + beer))).containsExactly("tiger");
			assertThat(slugs(list("?categoryId=999"))).isEmpty();
			assertThat(slugs(list("?visible=false"))).containsExactly("tiger");
			assertThat(slugs(list("?visible=true&categoryId=" + drinks))).containsExactly("coca");
		}

		@Test
		void searchesNameWithoutDiacriticsSkuAndBarcode() {
			create("Nước mắm Đệ Nhị", "sku", "NM-1", "barcode", "12345678").assertStatus(201);
			create("Giảm 50% đặc biệt", "sku", "KM_2").assertStatus(201);

			assertThat(slugs(list("?q=" + enc("NUOC mam de")))).containsExactly("nuoc-mam-de-nhi");
			assertThat(slugs(list("?q=" + enc("nước mắm")))).containsExactly("nuoc-mam-de-nhi");
			assertThat(slugs(list("?q=nm-1"))).containsExactly("nuoc-mam-de-nhi");
			assertThat(slugs(list("?q=345678"))).containsExactly("nuoc-mam-de-nhi");
			assertThat(slugs(list("?q=" + enc("%")))).containsExactly("giam-50-dac-biet");
			list("?q=%00").assertStatus(200);
			assertThat(slugs(list("?q=" + enc("m_2")))).containsExactly("giam-50-dac-biet");
			assertThat(slugs(list("?q=" + enc("\\")))).isEmpty();
			assertThat(slugs(list("?q=" + enc("  ")))).hasSize(2);
		}

		@ParameterizedTest
		@ValueSource(strings = { "page=0", "page=100001", "page=x", "size=0", "size=101", "visible=abc", "categoryId=x" })
		void invalidQueryIsReportedOnItsField(String query) {
			assertThat(api.get(BASE + "?" + query).assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactly(query.substring(0, query.indexOf('=')));
		}

		@Test
		void tooLongKeyword() {
			assertThat(api.get(BASE + "?q=" + "a".repeat(101)).assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactly("q");
		}

	}

	// ================================================================ US3 — sửa, ẩn/hiện

	@Nested
	class Update {

		long id;

		@BeforeEach
		void createCoca() {
			id = create("Coca", "sku", "C-1", "barcode", "12345678", "stock", 7).assertStatus(201)
				.json()
				.get("id")
				.asLong();
		}

		Response update(String name, Object... overrides) {
			Map<String, Object> body = body(name, "sku", "C-1", "barcode", "12345678", "visible", true, "version", 0);
			body.putAll(body(name, overrides));
			return api.put(BASE + "/" + id, HttpApi.JSON.writeValueAsString(body));
		}

		Response publicView() {
			return api.get("/api/products/coca");
		}

		@Test
		void newPriceIsVisibleToCustomersImmediately() {
			JsonNode p = update("Coca", "price", 12_000).assertStatus(200).json();

			assertThat(p.get("price").asLong()).isEqualTo(12_000);
			assertThat(p.get("version").asLong()).isEqualTo(1);
			assertThat(publicView().json().get("price").asLong()).isEqualTo(12_000);
		}

		@Test
		void renameKeepsSlugAndStockButUpdatesSearch() {
			JsonNode p = update("Nước ngọt Coca", "sku", "c-2", "barcode", null).assertStatus(200).json();

			assertThat(p.get("name").asString()).isEqualTo("Nước ngọt Coca");
			assertThat(p.get("slug").asString()).isEqualTo("coca");
			assertThat(p.get("sku").asString()).isEqualTo("C-2");
			assertThat(p.get("barcode").isNull()).isTrue();
			assertThat(p.get("stock").get("quantity").asInt()).isEqualTo(7);
			assertThat(p.get("stock").get("version").asLong()).isZero();
			assertThat(slugs(list("?q=" + enc("nuoc ngot")))).containsExactly("coca");
			assertThat(slugs(list("?q=12345678"))).isEmpty();
		}

		@Test
		void hideThenShowAgain() {
			update("Coca", "visible", false).assertStatus(200);
			publicView().assertProblem(404, "PRODUCT_NOT_FOUND");
			assertThat(slugs(list("?visible=false"))).containsExactly("coca");

			update("Coca", "visible", false, "version", 1).assertStatus(200);
			update("Coca", "visible", true, "version", 2).assertStatus(200);
			publicView().assertStatus(200);
		}

		@Test
		void moveToAnotherCategory() {
			long soda = data.category("nuoc-ngot", drinks, true);

			assertThat(update("Coca", "categoryId", soda).assertStatus(200).json().get("categoryName").asString())
				.isEqualTo("nuoc-ngot");
			update("Coca", "categoryId", 999, "version", 1).assertProblem(422, "PRODUCT_CATEGORY_NOT_FOUND");
		}

		@Test
		void staleVersionDoesNotOverwrite() {
			update("Coca", "price", 12_000).assertStatus(200);

			update("Coca", "price", 9_000).assertProblem(409, "PRODUCT_VERSION_CONFLICT");
			assertThat(publicView().json().get("price").asLong()).isEqualTo(12_000);
		}

		@Test
		void duplicatesOfOtherProductsAreRejected() {
			create("Pepsi", "sku", "P-1", "barcode", "87654321").assertStatus(201);

			update("PEPSI").assertProblem(409, "PRODUCT_NAME_DUPLICATED");
			update("Coca", "sku", "p-1").assertProblem(409, "PRODUCT_SKU_DUPLICATED");
			update("Coca", "barcode", "87654321").assertProblem(409, "PRODUCT_BARCODE_DUPLICATED");
		}

		@Test
		void requiredFieldsAndUnknownId() {
			assertThat(api.put(BASE + "/" + id, "{}").assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactlyInAnyOrder("name", "categoryId", "unit", "sku", "price", "visible", "version");
			assertThat(update("Coca", "sku", " ").assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactly("sku");
			id = 999;
			update("Coca").assertProblem(404, "PRODUCT_NOT_FOUND");
		}

	}

	// ================================================================ US6 — xoá

	@Nested
	class Delete {

		@Test
		void removesEverywhereAndFreesNameSkuBarcode() {
			long id = create("Coca", "sku", "C-1", "barcode", "12345678", "stock", 9).assertStatus(201)
				.json()
				.get("id")
				.asLong();

			api.delete(BASE + "/" + id).assertStatus(204);

			api.get(BASE + "/" + id).assertProblem(404, "PRODUCT_NOT_FOUND");
			api.get("/api/products/coca").assertProblem(404, "PRODUCT_NOT_FOUND");
			assertThat(slugs(list(""))).isEmpty();
			assertThat(jdbc.queryForObject("select count(*) from inventory", Long.class)).isZero();
			api.delete(BASE + "/" + id).assertProblem(404, "PRODUCT_NOT_FOUND");
			assertThat(create("Coca", "sku", "C-1", "barcode", "12345678").assertStatus(201).json().get("slug").asString())
				.isEqualTo("coca");
		}

		@Test
		void categoryWithProductsCannotBeDeleted() {
			long id = data.product("coca-an", drinks, false, 0);

			api.delete("/api/admin/categories/" + drinks).assertProblem(409, "CATEGORY_IN_USE");

			api.delete(BASE + "/" + id).assertStatus(204);
			api.delete("/api/admin/categories/" + drinks).assertStatus(204);
		}

	}

	@Test
	void anonymousIsRejectedAndNothingChanges() {
		HttpApi anonymous = new HttpApi(env.getProperty("local.server.port"));

		anonymous.get(BASE).assertProblem(401, "AUTH_REQUIRED");
		anonymous.post(BASE, HttpApi.JSON.writeValueAsString(body("Coca"))).assertProblem(401, "AUTH_REQUIRED");
		assertThat(data.count()).isZero();
	}

}
