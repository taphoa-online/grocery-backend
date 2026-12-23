package com.grocery.category;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** API công khai cho storefront (contracts/categories-public.md; US2). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CategoryPublicIT {

	static final String PUBLIC = "/api/categories";

	static final String ADMIN = "/api/admin/categories";

	/** Trường nội bộ không bao giờ lộ ra cho khách (FR-012). */
	static final Set<String> INTERNAL_FIELDS = Set.of("id", "parentId", "version", "visible", "sortOrder",
			"createdAt", "updatedAt");

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	CategoryTestData data;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new CategoryTestData(jdbc);
		data.clear();
	}

	static List<String> slugs(JsonNode array) {
		List<String> out = new ArrayList<>();
		array.forEach(n -> out.add(n.get("slug").asString()));
		return out;
	}

	/** Duyệt mọi nút (kể cả {@code parent}) và gom tên trường. */
	static Set<String> allFieldNames(JsonNode node) {
		Set<String> names = new java.util.HashSet<>();
		if (node.isArray()) {
			node.forEach(n -> names.addAll(allFieldNames(n)));
		}
		else if (node.isObject()) {
			node.propertyNames().forEach(name -> {
				names.add(name);
				names.addAll(allFieldNames(node.get(name)));
			});
		}
		return names;
	}

	@Test
	void onlyVisibleRootsInAdminOrder() {
		data.insert("Gia vi", null, true, 2);
		data.insert("Do uong", null, true, 0);
		data.insert("An", null, false, 1);
		data.insert("Banh keo", null, true, 3);

		assertThat(slugs(api.get(PUBLIC).assertStatus(200).json())).containsExactly("do-uong", "gia-vi", "banh-keo");
	}

	@Test
	void hiddenChildrenAreDroppedAndHiddenRootHidesItsChildren() {
		long drinks = data.insert("Do uong", null, true, 0);
		data.insert("Nuoc ngot", drinks, true, 0);
		data.insert("Bia", drinks, false, 1);
		long spices = data.insert("Gia vi", null, false, 1);
		data.insert("Muoi", spices, true, 0);

		JsonNode tree = api.get(PUBLIC).assertStatus(200).json();

		assertThat(slugs(tree)).containsExactly("do-uong");
		assertThat(slugs(tree.get(0).get("children"))).containsExactly("nuoc-ngot");
		api.get(PUBLIC + "/muoi").assertProblem(404, "CATEGORY_NOT_FOUND");
		api.get(PUBLIC + "/bia").assertProblem(404, "CATEGORY_NOT_FOUND");
	}

	@Test
	void rootDetailHasChildrenAndNoParent() {
		long drinks = data.insert("Do uong", null, true, 0);
		data.insert("Nuoc ngot", drinks, true, 0);

		JsonNode r = api.get(PUBLIC + "/do-uong").assertStatus(200).json();

		assertThat(r.get("name").asString()).isEqualTo("Do uong");
		assertThat(r.get("parent").isNull()).isTrue();
		assertThat(slugs(r.get("children"))).containsExactly("nuoc-ngot");
	}

	@Test
	void childDetailHasParentForBreadcrumb() {
		long drinks = data.insert("Do uong", null, true, 0);
		data.insert("Nuoc ngot", drinks, true, 0);

		JsonNode r = api.get(PUBLIC + "/nuoc-ngot").assertStatus(200).json();

		assertThat(r.get("parent").get("name").asString()).isEqualTo("Do uong");
		assertThat(r.get("parent").get("slug").asString()).isEqualTo("do-uong");
		assertThat(r.get("children").isEmpty()).isTrue();
	}

	@Test
	void unknownAndHiddenSlugGiveIdenticalNotFound() {
		data.insert("An", null, false, 0);

		JsonNode unknown = api.get(PUBLIC + "/khong-co").assertProblem(404, "CATEGORY_NOT_FOUND").json();
		JsonNode hidden = api.get(PUBLIC + "/an").assertProblem(404, "CATEGORY_NOT_FOUND").json();

		for (String field : List.of("code", "status", "title", "detail", "type")) {
			assertThat(hidden.get(field)).as(field).isEqualTo(unknown.get(field));
		}
	}

	@Test
	void slugIsCaseSensitive() {
		data.insert("Do uong", null, true, 0);
		api.get(PUBLIC + "/DO-UONG").assertProblem(404, "CATEGORY_NOT_FOUND");
	}

	@Test
	void emptyWhenNothingVisible() {
		assertThat(api.get(PUBLIC).assertStatus(200).json().isEmpty()).isTrue();
		data.insert("An", null, false, 0);
		assertThat(api.get(PUBLIC).assertStatus(200).json().isEmpty()).isTrue();
	}

	@Test
	void internalFieldsNeverExposed() {
		long drinks = data.insert("Do uong", null, true, 0);
		data.insert("Nuoc ngot", drinks, true, 0);

		assertThat(allFieldNames(api.get(PUBLIC).json())).doesNotContainAnyElementsOf(INTERNAL_FIELDS)
			.contains("name", "slug", "description", "children");
		assertThat(allFieldNames(api.get(PUBLIC + "/do-uong").json())).doesNotContainAnyElementsOf(INTERNAL_FIELDS);
		assertThat(allFieldNames(api.get(PUBLIC + "/nuoc-ngot").json())).doesNotContainAnyElementsOf(INTERNAL_FIELDS)
			.contains("parent");
	}

	@Test
	void adminChangesShowUpOnNextCall() {
		long a = api.post(ADMIN, "{\"name\":\"Đồ uống\"}").assertStatus(201).json().get("id").asLong();
		long b = api.post(ADMIN, "{\"name\":\"Gia vị\"}").assertStatus(201).json().get("id").asLong();
		assertThat(slugs(api.get(PUBLIC).json())).containsExactly("do-uong", "gia-vi");

		api.put(ADMIN + "/order", "{\"parentId\":null,\"orderedIds\":[" + b + "," + a + "]}").assertStatus(204);
		assertThat(slugs(api.get(PUBLIC).json())).containsExactly("gia-vi", "do-uong");

		api.put(ADMIN + "/" + b, "{\"name\":\"Gia vị\",\"visible\":false,\"version\":0}").assertStatus(200);
		assertThat(slugs(api.get(PUBLIC).json())).containsExactly("do-uong");
		api.get(PUBLIC + "/gia-vi").assertProblem(404, "CATEGORY_NOT_FOUND");
	}

}
