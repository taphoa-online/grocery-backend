package com.grocery.category.domain;

import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.domain.CategoryTree.Mode;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryTreeTest {

	private static final Instant T = Instant.parse("2026-12-22T00:00:00Z");

	static CategoryRow row(long id, Long parentId, String slug, boolean visible, int sortOrder) {
		return new CategoryRow(id, parentId, "Tên " + slug, slug, null, visible, sortOrder, 0, T, T);
	}

	private static List<String> slugs(List<CategoryNode> nodes) {
		return nodes.stream().map(n -> n.row().slug()).toList();
	}

	/** Đồ uống(1, hiện){Nước ngọt(11, hiện), Bia(12, ẩn)}, Gia vị(2, ẩn){Muối(21, hiện)}, Bánh(3, hiện). */
	private static final List<CategoryRow> ROWS = List.of(
			row(12, 1L, "bia", false, 1),
			row(3, null, "banh", true, 2),
			row(21, 2L, "muoi", true, 0),
			row(1, null, "do-uong", true, 0),
			row(11, 1L, "nuoc-ngot", true, 0),
			row(2, null, "gia-vi", false, 1));

	@Nested
	class Build {

		@Test
		void adminIncludesHiddenAndSorts() {
			List<CategoryNode> tree = CategoryTree.build(ROWS, Mode.ADMIN);

			assertThat(slugs(tree)).containsExactly("do-uong", "gia-vi", "banh");
			assertThat(slugs(tree.get(0).children())).containsExactly("nuoc-ngot", "bia");
			assertThat(slugs(tree.get(1).children())).containsExactly("muoi");
			assertThat(tree.get(2).children()).isEmpty();
		}

		@Test
		void publicDropsHiddenRootWithItsChildrenAndHiddenChildren() {
			List<CategoryNode> tree = CategoryTree.build(ROWS, Mode.PUBLIC);

			assertThat(slugs(tree)).containsExactly("do-uong", "banh");
			assertThat(slugs(tree.get(0).children())).containsExactly("nuoc-ngot");
		}

		@Test
		void emptyInput() {
			assertThat(CategoryTree.build(List.of(), Mode.ADMIN)).isEmpty();
			assertThat(CategoryTree.build(null, Mode.PUBLIC)).isEmpty();
		}

		@Test
		void orphanChildIsSkipped() {
			List<CategoryRow> rows = List.of(row(1, null, "a", true, 0), row(5, 99L, "mo-coi", true, 0));
			List<CategoryNode> tree = CategoryTree.build(rows, Mode.ADMIN);

			assertThat(slugs(tree)).containsExactly("a");
			assertThat(tree.get(0).children()).isEmpty();
		}

		@Test
		void grandchildIsSkipped() {
			List<CategoryRow> rows = List.of(row(1, null, "a", true, 0), row(2, 1L, "b", true, 0),
					row(3, 2L, "c", true, 0));
			List<CategoryNode> tree = CategoryTree.build(rows, Mode.ADMIN);

			assertThat(slugs(tree.get(0).children())).containsExactly("b");
			assertThat(tree.get(0).children().get(0).children()).isEmpty();
		}

		@Test
		void equalSortOrderFallsBackToId() {
			List<CategoryRow> rows = List.of(row(9, null, "z", true, 0), row(4, null, "y", true, 0));
			assertThat(slugs(CategoryTree.build(rows, Mode.ADMIN))).containsExactly("y", "z");
		}

	}

	@Nested
	class Find {

		@Test
		void findRootById() {
			Optional<Found> found = CategoryTree.findById(CategoryTree.build(ROWS, Mode.ADMIN), 1L);

			assertThat(found).isPresent();
			assertThat(found.get().node().row().slug()).isEqualTo("do-uong");
			assertThat(slugs(found.get().node().children())).containsExactly("nuoc-ngot", "bia");
			assertThat(found.get().parent()).isNull();
		}

		@Test
		void findChildByIdHasParent() {
			Found found = CategoryTree.findById(CategoryTree.build(ROWS, Mode.ADMIN), 12L).orElseThrow();

			assertThat(found.node().row().slug()).isEqualTo("bia");
			assertThat(found.parent().slug()).isEqualTo("do-uong");
		}

		@Test
		void findBySlugInPublicTree() {
			List<CategoryNode> tree = CategoryTree.build(ROWS, Mode.PUBLIC);

			assertThat(CategoryTree.findBySlug(tree, "nuoc-ngot")).map(f -> f.parent().slug()).contains("do-uong");
			assertThat(CategoryTree.findBySlug(tree, "banh")).map(Found::parent).isEmpty();
		}

		@Test
		void hiddenIsNotFoundInPublicTree() {
			List<CategoryNode> tree = CategoryTree.build(ROWS, Mode.PUBLIC);

			assertThat(CategoryTree.findBySlug(tree, "bia")).isEmpty();
			assertThat(CategoryTree.findBySlug(tree, "gia-vi")).isEmpty();
			assertThat(CategoryTree.findBySlug(tree, "muoi")).isEmpty();
		}

		@Test
		void notFoundAndNulls() {
			List<CategoryNode> tree = CategoryTree.build(ROWS, Mode.ADMIN);

			assertThat(CategoryTree.findById(tree, 404L)).isEmpty();
			assertThat(CategoryTree.findById(tree, null)).isEmpty();
			assertThat(CategoryTree.findBySlug(tree, null)).isEmpty();
			assertThat(CategoryTree.findBySlug(List.of(), "do-uong")).isEmpty();
		}

		@Test
		void slugIsCaseSensitive() {
			assertThat(CategoryTree.findBySlug(CategoryTree.build(ROWS, Mode.ADMIN), "Do-Uong")).isEmpty();
		}

	}

}
