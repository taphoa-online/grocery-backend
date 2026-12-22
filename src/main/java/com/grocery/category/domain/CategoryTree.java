package com.grocery.category.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * P9 — dựng cây danh mục 2 cấp từ danh sách phẳng và tìm một nút (research.md R6).
 * <p>
 * Dữ liệu bất thường (con trỏ tới cha không tồn tại, cấp 3) bị bỏ qua thay vì ném lỗi.
 */
public final class CategoryTree {

	private static final Comparator<CategoryRow> ORDER = Comparator.comparingInt(CategoryRow::sortOrder)
		.thenComparing(CategoryRow::id);

	private CategoryTree() {
	}

	/** {@code ADMIN}: mọi danh mục. {@code PUBLIC}: chỉ danh mục hiển thị với khách (FR-005b). */
	public enum Mode {

		ADMIN, PUBLIC

	}

	/** Nút tìm được và danh mục cha của nó ({@code null} nếu là gốc). */
	public record Found(CategoryNode node, CategoryRow parent) {
	}

	public static List<CategoryNode> build(List<CategoryRow> rows, Mode mode) {
		if (rows == null || rows.isEmpty()) {
			return List.of();
		}
		boolean publicOnly = mode == Mode.PUBLIC;
		Map<Long, List<CategoryRow>> childrenByParent = rows.stream()
			.filter(r -> !r.isRoot())
			.collect(Collectors.groupingBy(CategoryRow::parentId));

		return rows.stream()
			.filter(CategoryRow::isRoot)
			.filter(root -> !publicOnly || CategoryRules.isPubliclyVisible(root.visible(), null))
			.sorted(ORDER)
			.map(root -> new CategoryNode(root,
					childrenByParent.getOrDefault(root.id(), List.of())
						.stream()
						.filter(child -> !publicOnly || CategoryRules.isPubliclyVisible(child.visible(), root.visible()))
						.sorted(ORDER)
						.map(child -> new CategoryNode(child, List.of()))
						.toList()))
			.toList();
	}

	public static Optional<Found> findById(List<CategoryNode> tree, Long id) {
		return id == null ? Optional.empty() : find(tree, row -> id.equals(row.id()));
	}

	/** So slug chính xác (phân biệt hoa thường). */
	public static Optional<Found> findBySlug(List<CategoryNode> tree, String slug) {
		return slug == null ? Optional.empty() : find(tree, row -> slug.equals(row.slug()));
	}

	private static Optional<Found> find(List<CategoryNode> tree, Predicate<CategoryRow> match) {
		for (CategoryNode root : Objects.requireNonNullElse(tree, List.<CategoryNode>of())) {
			if (match.test(root.row())) {
				return Optional.of(new Found(root, null));
			}
			for (CategoryNode child : root.children()) {
				if (match.test(child.row())) {
					return Optional.of(new Found(child, root.row()));
				}
			}
		}
		return Optional.empty();
	}

}
