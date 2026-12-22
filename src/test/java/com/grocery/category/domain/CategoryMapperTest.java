package com.grocery.category.domain;

import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryMapperTest {

	private static final Instant CREATED = Instant.parse("2026-12-22T08:00:00Z");

	private static final Instant UPDATED = Instant.parse("2026-12-22T09:30:00Z");

	private static final CategoryRow ROOT = new CategoryRow(1L, null, "Đồ uống", "do-uong", "Nước, bia", true, 0, 3,
			CREATED, UPDATED);

	private static final CategoryRow CHILD = new CategoryRow(7L, 1L, "Nước ngọt", "nuoc-ngot", null, false, 2, 1,
			CREATED, UPDATED);

	private static final CategoryNode TREE = new CategoryNode(ROOT, List.of(new CategoryNode(CHILD, List.of())));

	private static final List<String> ADMIN_ONLY_FIELDS = List.of("id", "parentId", "version", "visible",
			"sortOrder", "createdAt", "updatedAt");

	private static List<String> componentNames(Class<? extends Record> type) {
		return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
	}

	@Test
	void toAdminCopiesAllFieldsAndChildren() {
		AdminCategoryResponse r = CategoryMapper.toAdmin(TREE);

		assertThat(r).isEqualTo(new AdminCategoryResponse(1L, null, "Đồ uống", "do-uong", "Nước, bia", true, 0, 3,
				CREATED, UPDATED, List.of(new AdminCategoryResponse(7L, 1L, "Nước ngọt", "nuoc-ngot", null, false, 2,
						1, CREATED, UPDATED, List.of()))));
	}

	@Test
	void toPublicKeepsOnlyPublicFields() {
		PublicCategoryResponse r = CategoryMapper.toPublic(TREE);

		assertThat(r).isEqualTo(new PublicCategoryResponse("Đồ uống", "do-uong", "Nước, bia",
				List.of(new PublicCategoryResponse("Nước ngọt", "nuoc-ngot", null, List.of()))));
	}

	@Test
	void publicDetailOfRootHasNoParent() {
		PublicCategoryDetailResponse r = CategoryMapper.toPublicDetail(new Found(TREE, null));

		assertThat(r.parent()).isNull();
		assertThat(r.children()).extracting(PublicCategoryResponse::slug).containsExactly("nuoc-ngot");
	}

	@Test
	void publicDetailOfChildHasParentRef() {
		PublicCategoryDetailResponse r = CategoryMapper.toPublicDetail(new Found(new CategoryNode(CHILD, null), ROOT));

		assertThat(r.parent()).isEqualTo(new PublicCategoryDetailResponse.ParentRef("Đồ uống", "do-uong"));
		assertThat(r.children()).isEmpty();
	}

	@Test
	void publicTypesNeverExposeAdminFields() {
		assertThat(componentNames(PublicCategoryResponse.class)).doesNotContainAnyElementsOf(ADMIN_ONLY_FIELDS);
		assertThat(componentNames(PublicCategoryDetailResponse.class)).doesNotContainAnyElementsOf(ADMIN_ONLY_FIELDS);
		assertThat(componentNames(PublicCategoryDetailResponse.ParentRef.class))
			.doesNotContainAnyElementsOf(ADMIN_ONLY_FIELDS);
	}

}
