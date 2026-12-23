package com.grocery.category;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** API quản trị danh mục qua HTTP thật (contracts/categories-admin.md; US1, US3, US4, US5). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CategoryAdminIT {

	static final String BASE = "/api/admin/categories";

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

	// ---------------------------------------------------------------- tiện ích

	Response create(String name, Long parentId) {
		String parent = parentId == null ? "null" : parentId.toString();
		return api.post(BASE, "{\"name\":" + quote(name) + ",\"parentId\":" + parent + "}");
	}

	long createId(String name, Long parentId) {
		return create(name, parentId).assertStatus(201).json().get("id").asLong();
	}

	static String quote(String s) {
		return HttpApi.JSON.writeValueAsString(s);
	}

	static List<String> slugs(JsonNode array) {
		List<String> out = new ArrayList<>();
		array.forEach(n -> out.add(n.get("slug").asString()));
		return out;
	}

	// ================================================================ US1 — tạo và xem

	@Nested
	class CreateAndView {

		@Test
		void createRootNormalizesNameAndFillsDefaults() {
			Response r = create("  Đồ   uống ", null).assertStatus(201);

			JsonNode c = r.json();
			assertThat(r.raw().headers().firstValue("Location")).contains(BASE + "/" + c.get("id").asLong());
			assertThat(c.get("name").asString()).isEqualTo("Đồ uống");
			assertThat(c.get("slug").asString()).isEqualTo("do-uong");
			assertThat(c.get("parentId").isNull()).isTrue();
			assertThat(c.get("description").isNull()).isTrue();
			assertThat(c.get("visible").asBoolean()).isTrue();
			assertThat(c.get("sortOrder").asInt()).isZero();
			assertThat(c.get("version").asLong()).isZero();
			assertThat(c.get("createdAt").asString()).endsWith("Z");
			assertThat(c.get("children").isEmpty()).isTrue();
		}

		@Test
		void nextRootGoesLast() {
			create("Đồ uống", null).assertStatus(201);
			assertThat(create("Gia vị", null).assertStatus(201).json().get("sortOrder").asInt()).isEqualTo(1);
		}

		@Test
		void descriptionIsTrimmedAndBlankBecomesNull() {
			Response r = api.post(BASE, "{\"name\":\"Gia vị\",\"description\":\"  Muối, tiêu  \"}").assertStatus(201);
			assertThat(r.json().get("description").asString()).isEqualTo("Muối, tiêu");

			Response blank = api.post(BASE, "{\"name\":\"Bánh\",\"description\":\"   \"}").assertStatus(201);
			assertThat(blank.json().get("description").isNull()).isTrue();
		}

		@Test
		void duplicateNameIgnoringCaseAndSpacesIsRejected() {
			create("Đồ uống", null).assertStatus(201);

			Response r = create(" đồ   UỐNG ", null).assertProblem(409, "CATEGORY_NAME_DUPLICATED");
			assertThat(r.json().get("detail").asString()).isEqualTo("Tên danh mục đã tồn tại");
			assertThat(data.count()).isEqualTo(1);
		}

		@Test
		void invalidFieldsAreReportedPerField() {
			assertThat(create("   ", null).assertProblem(400, "VALIDATION_FAILED").errorFields()).containsExactly("name");
			assertThat(create("a".repeat(101), null).assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactly("name");
			assertThat(create("a".repeat(100), null).status()).isEqualTo(201);

			Response r = api.post(BASE, "{\"name\":\"X\",\"description\":" + quote("d".repeat(501)) + "}");
			assertThat(r.assertProblem(400, "VALIDATION_FAILED").errorFields()).containsExactly("description");
			assertThat(api.post(BASE, "{}").assertProblem(400, "VALIDATION_FAILED").errorFields())
				.containsExactly("name");
		}

		@Test
		void createChildUnderRoot() {
			long root = createId("Đồ uống", null);

			JsonNode child = create("Nước ngọt", root).assertStatus(201).json();
			assertThat(child.get("parentId").asLong()).isEqualTo(root);
			assertThat(child.get("sortOrder").asInt()).isZero();
			assertThat(create("Bia", root).assertStatus(201).json().get("sortOrder").asInt()).isEqualTo(1);
		}

		@Test
		void parentMustBeRoot() {
			long root = createId("Đồ uống", null);
			long child = createId("Nước ngọt", root);

			create("Có ga", child).assertProblem(422, "CATEGORY_INVALID_PARENT");
		}

		@Test
		void parentMustExist() {
			create("Nước ngọt", 999L).assertProblem(422, "CATEGORY_PARENT_NOT_FOUND");
			assertThat(data.count()).isZero();
		}

		@Test
		void emojiOnlyNameGetsFallbackSlug() {
			assertThat(create("🥬🥕", null).assertStatus(201).json().get("slug").asString()).isEqualTo("danh-muc");
		}

		@Test
		void differentNamesWithSameSlugGetSuffix() {
			create("Rau củ", null).assertStatus(201);
			assertThat(create("Rau-củ", null).assertStatus(201).json().get("slug").asString()).isEqualTo("rau-cu-2");
		}

		@Test
		void treeIncludesHiddenInOrder() {
			long drinks = data.insert("Do uong", null, true, 1);
			long spices = data.insert("Gia vi", null, false, 0);
			data.insert("Bia", drinks, false, 1);
			data.insert("Nuoc ngot", drinks, true, 0);

			JsonNode tree = api.get(BASE).assertStatus(200).json();

			assertThat(slugs(tree)).containsExactly("gia-vi", "do-uong");
			assertThat(tree.get(0).get("visible").asBoolean()).isFalse();
			assertThat(tree.get(0).get("id").asLong()).isEqualTo(spices);
			assertThat(slugs(tree.get(1).get("children"))).containsExactly("nuoc-ngot", "bia");
		}

		@Test
		void emptyTree() {
			assertThat(api.get(BASE).assertStatus(200).json().isEmpty()).isTrue();
		}

		@Test
		void getById() {
			long root = createId("Đồ uống", null);
			long child = createId("Nước ngọt", root);

			JsonNode r = api.get(BASE + "/" + root).assertStatus(200).json();
			assertThat(slugs(r.get("children"))).containsExactly("nuoc-ngot");

			JsonNode c = api.get(BASE + "/" + child).assertStatus(200).json();
			assertThat(c.get("parentId").asLong()).isEqualTo(root);
			assertThat(c.get("children").isEmpty()).isTrue();
		}

		@Test
		void getUnknownOrInvalidId() {
			api.get(BASE + "/999").assertProblem(404, "CATEGORY_NOT_FOUND");

			Response r = api.get(BASE + "/abc").assertProblem(400, "VALIDATION_FAILED");
			assertThat(r.json().get("errors").get(0).get("reason").asString()).isEqualTo("INVALID_TYPE");
		}

	}

	// ================================================================ US3 — sửa, ẩn/hiện, đổi cha

	Response update(long id, String name, Long parentId, boolean visible, long version) {
		String parent = parentId == null ? "null" : parentId.toString();
		return api.put(BASE + "/" + id, "{\"name\":" + quote(name) + ",\"description\":null,\"parentId\":" + parent
				+ ",\"visible\":" + visible + ",\"version\":" + version + "}");
	}

	JsonNode getOne(long id) {
		return api.get(BASE + "/" + id).assertStatus(200).json();
	}

	@Nested
	class Update {

		@Test
		void renameBumpsVersionKeepsSlug() {
			JsonNode before = create("Bánh kẹo", null).assertStatus(201).json();
			long id = before.get("id").asLong();

			JsonNode after = update(id, "  Bánh kẹo &  Snack ", null, true, 0).assertStatus(200).json();

			assertThat(after.get("name").asString()).isEqualTo("Bánh kẹo & Snack");
			assertThat(after.get("version").asLong()).isEqualTo(1);
			assertThat(after.get("slug").asString()).isEqualTo("banh-keo");
			assertThat(after.get("createdAt").asString()).isEqualTo(before.get("createdAt").asString());
			assertThat(after.get("updatedAt").asString()).isNotEqualTo(before.get("updatedAt").asString());
		}

		@Test
		void descriptionCanBeSetAndCleared() {
			long id = createId("Gia vị", null);

			Response r = api.put(BASE + "/" + id,
					"{\"name\":\"Gia vị\",\"description\":\"  Muối  \",\"parentId\":null,\"visible\":true,\"version\":0}");
			assertThat(r.assertStatus(200).json().get("description").asString()).isEqualTo("Muối");
			assertThat(update(id, "Gia vị", null, true, 1).assertStatus(200).json().get("description").isNull()).isTrue();
		}

		@Test
		void renameToOtherCategoryNameIsRejected() {
			createId("Đồ uống", null);
			long id = createId("Gia vị", null);

			update(id, "ĐỒ UỐNG", null, true, 0).assertProblem(409, "CATEGORY_NAME_DUPLICATED");
			assertThat(getOne(id).get("name").asString()).isEqualTo("Gia vị");
		}

		@Test
		void renameOnlyChangingCaseOfItselfIsAllowed() {
			long id = createId("Đồ uống", null);
			assertThat(update(id, "ĐỒ UỐNG", null, true, 0).assertStatus(200).json().get("name").asString())
				.isEqualTo("ĐỒ UỐNG");
		}

		@Test
		void hideTwiceIsIdempotent() {
			long id = createId("Đồ uống", null);

			assertThat(update(id, "Đồ uống", null, false, 0).assertStatus(200).json().get("visible").asBoolean())
				.isFalse();
			assertThat(update(id, "Đồ uống", null, false, 1).assertStatus(200).json().get("version").asLong())
				.isEqualTo(2);
		}

		@Test
		void staleVersionIsRejected() {
			long id = createId("Đồ uống", null);
			update(id, "Nước", null, true, 0).assertStatus(200);

			update(id, "Bia", null, true, 0).assertProblem(409, "CATEGORY_VERSION_CONFLICT");
			assertThat(getOne(id).get("name").asString()).isEqualTo("Nước");
		}

		@Test
		void missingVersionOrVisibleIsValidationError() {
			long id = createId("Đồ uống", null);

			assertThat(api.put(BASE + "/" + id, "{\"name\":\"X\",\"visible\":true}")
				.assertProblem(400, "VALIDATION_FAILED")
				.errorFields()).containsExactly("version");
			assertThat(api.put(BASE + "/" + id, "{\"name\":\"X\",\"version\":0}")
				.assertProblem(400, "VALIDATION_FAILED")
				.errorFields()).containsExactly("visible");
		}

		@Test
		void unknownIdIsNotFound() {
			update(999, "X", null, true, 0).assertProblem(404, "CATEGORY_NOT_FOUND");
		}

		@Test
		void moveChildToOtherParentGoesLastAndKeepsOldOrder() {
			long drinks = createId("Đồ uống", null);
			long snacks = createId("Bánh kẹo", null);
			createId("Nước ngọt", drinks);
			long beer = createId("Bia", drinks);
			createId("Trà", drinks);
			createId("Kẹo", snacks);

			JsonNode moved = update(beer, "Bia", snacks, true, 0).assertStatus(200).json();

			assertThat(moved.get("parentId").asLong()).isEqualTo(snacks);
			assertThat(moved.get("sortOrder").asInt()).isEqualTo(1);
			assertThat(moved.get("slug").asString()).isEqualTo("bia");
			assertThat(slugs(getOne(drinks).get("children"))).containsExactly("nuoc-ngot", "tra");
			assertThat(slugs(getOne(snacks).get("children"))).containsExactly("keo", "bia");
		}

		@Test
		void moveChildToRoot() {
			long drinks = createId("Đồ uống", null);
			createId("Gia vị", null);
			long beer = createId("Bia", drinks);

			JsonNode moved = update(beer, "Bia", null, true, 0).assertStatus(200).json();

			assertThat(moved.get("parentId").isNull()).isTrue();
			assertThat(slugs(api.get(BASE).json())).containsExactly("do-uong", "gia-vi", "bia");
		}

		@Test
		void cannotBeItsOwnParent() {
			long id = createId("Đồ uống", null);
			update(id, "Đồ uống", id, true, 0).assertProblem(422, "CATEGORY_INVALID_PARENT");
		}

		@Test
		void rootWithChildrenCannotBecomeChild() {
			long drinks = createId("Đồ uống", null);
			long spices = createId("Gia vị", null);
			createId("Bia", drinks);

			update(drinks, "Đồ uống", spices, true, 0).assertProblem(422, "CATEGORY_INVALID_PARENT");
		}

		@Test
		void parentMustExist() {
			long id = createId("Đồ uống", null);
			update(id, "Đồ uống", 999L, true, 0).assertProblem(422, "CATEGORY_PARENT_NOT_FOUND");
		}

		@Test
		void newParentWithFiftyChildrenIsFull() {
			data.seed(1, 50);
			long full = 1L;
			long other = createId("Đồ uống", null);
			long beer = createId("Bia", other);

			Response r = update(beer, "Bia", full, true, 0).assertProblem(422, "CATEGORY_LIMIT_REACHED");
			assertThat(r.json().get("detail").asString()).contains("50");
		}

		@Test
		void stayingUnderFullParentIsAllowed() {
			data.seed(1, 50);
			long child = jdbc.queryForObject("select min(id) from category where parent_id = 1", Long.class);

			update(child, "Đổi tên", 1L, false, 0).assertStatus(200);
		}

	}

	// ================================================================ US4 — sắp xếp theo cấp

	Response reorder(Long parentId, long... ids) {
		StringBuilder list = new StringBuilder();
		for (long id : ids) {
			list.append(list.isEmpty() ? "" : ",").append(id);
		}
		return api.put(BASE + "/order", "{\"parentId\":" + parentId + ",\"orderedIds\":[" + list + "]}");
	}

	@Nested
	class Reorder {

		@Test
		void reorderRoots() {
			long a = createId("Đồ uống", null);
			long b = createId("Gia vị", null);
			long c = createId("Bánh kẹo", null);

			Response r = reorder(null, c, a, b).assertStatus(204);

			assertThat(r.json()).isNull();
			assertThat(slugs(api.get(BASE).json())).containsExactly("banh-keo", "do-uong", "gia-vi");
		}

		@Test
		void reorderChildrenOnlyTouchesThatLevel() {
			long drinks = createId("Đồ uống", null);
			long spices = createId("Gia vị", null);
			long soda = createId("Nước ngọt", drinks);
			long beer = createId("Bia", drinks);
			createId("Muối", spices);
			createId("Tiêu", spices);

			reorder(drinks, beer, soda).assertStatus(204);

			JsonNode tree = api.get(BASE).json();
			assertThat(slugs(tree)).containsExactly("do-uong", "gia-vi");
			assertThat(slugs(tree.get(0).get("children"))).containsExactly("bia", "nuoc-ngot");
			assertThat(slugs(tree.get(1).get("children"))).containsExactly("muoi", "tieu");
		}

		@Test
		void listMustMatchLevelExactly() {
			long a = createId("Đồ uống", null);
			long b = createId("Gia vị", null);
			long c = createId("Bánh kẹo", null);
			long child = createId("Bia", a);

			reorder(null, c, a).assertProblem(422, "CATEGORY_ORDER_INVALID");
			reorder(null, c, a, b, 999).assertProblem(422, "CATEGORY_ORDER_INVALID");
			reorder(null, c, a, a, b).assertProblem(422, "CATEGORY_ORDER_INVALID");
			reorder(null, c, a, child).assertProblem(422, "CATEGORY_ORDER_INVALID");
			reorder(null).assertProblem(422, "CATEGORY_ORDER_INVALID");

			assertThat(slugs(api.get(BASE).json())).containsExactly("do-uong", "gia-vi", "banh-keo");
		}

		@Test
		void emptyLevelAcceptsEmptyList() {
			long a = createId("Đồ uống", null);
			reorder(a).assertStatus(204);
		}

		@Test
		void unknownParentIsNotFound() {
			reorder(999L).assertProblem(404, "CATEGORY_NOT_FOUND");
		}

		@Test
		void childParentHasNoLevelToOrder() {
			long a = createId("Đồ uống", null);
			long child = createId("Bia", a);

			reorder(child).assertProblem(422, "CATEGORY_ORDER_INVALID");
		}

		@Test
		void missingOrderedIdsIsValidationError() {
			assertThat(api.put(BASE + "/order", "{\"parentId\":null}")
				.assertProblem(400, "VALIDATION_FAILED")
				.errorFields()).containsExactly("orderedIds");
		}

		@Test
		void reorderDoesNotBumpVersionOrUpdatedAt() {
			JsonNode a = create("Đồ uống", null).assertStatus(201).json();
			long aId = a.get("id").asLong();
			long b = createId("Gia vị", null);

			reorder(null, b, aId).assertStatus(204);

			JsonNode after = getOne(aId);
			assertThat(after.get("sortOrder").asInt()).isEqualTo(1);
			assertThat(after.get("version").asLong()).isZero();
			assertThat(after.get("updatedAt").asString()).isEqualTo(a.get("updatedAt").asString());
			update(aId, "Đồ uống", null, true, 0).assertStatus(200);
		}

	}

	// ================================================================ US5 — xoá

	@Nested
	class Delete {

		@Test
		void deleteEmptyCategoryKeepsOthersInOrder() {
			createId("Đồ uống", null);
			long b = createId("Gia vị", null);
			createId("Bánh kẹo", null);

			Response r = api.delete(BASE + "/" + b).assertStatus(204);

			assertThat(r.json()).isNull();
			assertThat(slugs(api.get(BASE).json())).containsExactly("do-uong", "banh-keo");
			api.delete(BASE + "/" + b).assertProblem(404, "CATEGORY_NOT_FOUND");
		}

		@Test
		void deleteChild() {
			long drinks = createId("Đồ uống", null);
			long beer = createId("Bia", drinks);

			api.delete(BASE + "/" + beer).assertStatus(204);
			assertThat(getOne(drinks).get("children").isEmpty()).isTrue();
		}

		@Test
		void rootWithChildrenIsInUse() {
			long drinks = createId("Đồ uống", null);
			createId("Bia", drinks);

			api.delete(BASE + "/" + drinks).assertProblem(409, "CATEGORY_IN_USE");
			assertThat(data.count()).isEqualTo(2);
		}

		@Test
		void recreateAfterDeleteReusesSlug() {
			long id = createId("Đồ uống", null);
			api.delete(BASE + "/" + id).assertStatus(204);

			assertThat(create("Đồ uống", null).assertStatus(201).json().get("slug").asString()).isEqualTo("do-uong");
		}

		@Test
		void unknownOrInvalidId() {
			api.delete(BASE + "/999").assertProblem(404, "CATEGORY_NOT_FOUND");
			api.delete(BASE + "/abc").assertProblem(400, "VALIDATION_FAILED");
		}

	}

}
