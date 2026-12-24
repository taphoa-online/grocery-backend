package com.grocery.category.domain;

import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.domain.CategoryTree.Mode;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Phạm vi danh mục khi xem sản phẩm: một danh mục gốc gồm chính nó và các con. Quy tắc hiển thị với khách
 * (FR-005b của 002) chỉ nằm ở {@link CategoryTree}, nơi khác không viết lại.
 */
public final class CategoryScopes {

	private CategoryScopes() {
	}

	/** Id các danh mục có sản phẩm cần hiện khi khách mở {@code slug}; rỗng nếu khách không thấy danh mục đó. */
	public static Optional<Set<Long>> publicIds(List<CategoryRow> rows, String slug) {
		return CategoryTree.findBySlug(CategoryTree.build(rows, Mode.PUBLIC), slug).map(CategoryScopes::idsOf);
	}

	/** Id mọi danh mục khách thấy được. */
	public static Set<Long> visibleIds(List<CategoryRow> rows) {
		return CategoryTree.build(rows, Mode.PUBLIC)
			.stream()
			.flatMap(root -> idsOf(new Found(root, null)).stream())
			.collect(Collectors.toUnmodifiableSet());
	}

	/** Danh mục và cha của nó nếu khách thấy được, ngược lại rỗng. */
	public static Optional<Found> publicCategory(List<CategoryRow> rows, Long id) {
		return CategoryTree.findById(CategoryTree.build(rows, Mode.PUBLIC), id);
	}

	/** Như {@link #publicIds} nhưng cho quản trị: gồm cả danh mục ẩn. Id lạ → tập rỗng. */
	public static Set<Long> adminIds(List<CategoryRow> rows, Long id) {
		return CategoryTree.findById(CategoryTree.build(rows, Mode.ADMIN), id)
			.map(CategoryScopes::idsOf)
			.orElse(Set.of());
	}

	private static Set<Long> idsOf(Found found) {
		return Stream.concat(Stream.of(found.node()), found.node().children().stream())
			.map(node -> node.row().id())
			.collect(Collectors.toUnmodifiableSet());
	}

}
