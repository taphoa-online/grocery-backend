package com.grocery.category.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.grocery.category.domain.CategoryTreeTest.row;
import static org.assertj.core.api.Assertions.assertThat;

class CategoryScopesTest {

	/** Đồ uống(1, hiện){Nước ngọt(11, hiện), Bia(12, ẩn)}, Gia vị(2, ẩn){Muối(21, hiện)}. */
	private static final List<CategoryRow> ROWS = List.of(
			row(1, null, "do-uong", true, 0),
			row(11, 1L, "nuoc-ngot", true, 0),
			row(12, 1L, "bia", false, 1),
			row(2, null, "gia-vi", false, 1),
			row(21, 2L, "muoi", true, 0));

	@Test
	void publicRootIncludesItselfAndVisibleChildren() {
		assertThat(CategoryScopes.publicIds(ROWS, "do-uong").orElseThrow()).containsExactlyInAnyOrder(1L, 11L);
	}

	@Test
	void publicChildIsOnlyItself() {
		assertThat(CategoryScopes.publicIds(ROWS, "nuoc-ngot").orElseThrow()).containsExactly(11L);
	}

	@Test
	void publicScopeIsEmptyWhenCustomerCannotSeeCategory() {
		assertThat(CategoryScopes.publicIds(ROWS, "bia")).isEmpty();
		assertThat(CategoryScopes.publicIds(ROWS, "gia-vi")).isEmpty();
		assertThat(CategoryScopes.publicIds(ROWS, "muoi")).as("con của danh mục ẩn").isEmpty();
		assertThat(CategoryScopes.publicIds(ROWS, "khong-co")).isEmpty();
		assertThat(CategoryScopes.publicIds(ROWS, null)).isEmpty();
		assertThat(CategoryScopes.publicIds(List.of(), "do-uong")).isEmpty();
	}

	@Test
	void visibleIdsSkipHiddenCategoriesAndChildrenOfHiddenRoots() {
		assertThat(CategoryScopes.visibleIds(ROWS)).containsExactlyInAnyOrder(1L, 11L);
		assertThat(CategoryScopes.visibleIds(List.of(row(2, null, "gia-vi", false, 0)))).isEmpty();
		assertThat(CategoryScopes.visibleIds(List.of())).isEmpty();
	}

	@Test
	void adminScopeIncludesHidden() {
		assertThat(CategoryScopes.adminIds(ROWS, 1L)).containsExactlyInAnyOrder(1L, 11L, 12L);
		assertThat(CategoryScopes.adminIds(ROWS, 2L)).containsExactlyInAnyOrder(2L, 21L);
		assertThat(CategoryScopes.adminIds(ROWS, 12L)).containsExactly(12L);
	}

	@Test
	void adminScopeOfUnknownIdIsEmpty() {
		assertThat(CategoryScopes.adminIds(ROWS, 99L)).isEmpty();
		assertThat(CategoryScopes.adminIds(ROWS, null)).isEmpty();
	}

	@Test
	void publicCategoryGivesParentForBreadcrumb() {
		assertThat(CategoryScopes.publicCategory(ROWS, 11L)).hasValueSatisfying(found -> {
			assertThat(found.node().row().slug()).isEqualTo("nuoc-ngot");
			assertThat(found.parent().slug()).isEqualTo("do-uong");
		});
		assertThat(CategoryScopes.publicCategory(ROWS, 1L).orElseThrow().parent()).isNull();
	}

	@Test
	void publicCategoryIsEmptyWhenHidden() {
		assertThat(CategoryScopes.publicCategory(ROWS, 12L)).isEmpty();
		assertThat(CategoryScopes.publicCategory(ROWS, 21L)).isEmpty();
		assertThat(CategoryScopes.publicCategory(ROWS, 99L)).isEmpty();
	}

}
