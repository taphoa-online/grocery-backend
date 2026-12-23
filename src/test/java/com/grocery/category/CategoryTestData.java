package com.grocery.category;

import org.springframework.jdbc.core.JdbcTemplate;

/** Seed / dọn bảng {@code category} trực tiếp bằng SQL cho integration test. */
final class CategoryTestData {

	private final JdbcTemplate jdbc;

	CategoryTestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	void clear() {
		// CASCADE: product có khoá ngoại tới category nên TRUNCATE trần sẽ bị từ chối.
		jdbc.execute("TRUNCATE category RESTART IDENTITY CASCADE");
	}

	/** Chèn một danh mục, trả id. {@code name} phải duy nhất; slug và name_key sinh đơn giản từ name. */
	long insert(String name, Long parentId, boolean visible, int sortOrder) {
		String slug = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
		return jdbc.queryForObject("""
				insert into category (parent_id, name, name_key, slug, visible, sort_order, created_at, updated_at)
				values (?, ?, lower(?), ?, ?, ?, now(), now()) returning id
				""", Long.class, parentId, name, name, slug, visible, sortOrder);
	}

	/** Chèn nhanh {@code roots} danh mục gốc, mỗi gốc {@code childrenPerRoot} con (tên/slug ASCII). */
	void seed(int roots, int childrenPerRoot) {
		jdbc.update("""
				insert into category (parent_id, name, name_key, slug, visible, sort_order, created_at, updated_at)
				select null, 'Goc ' || r, 'goc ' || r, 'goc-' || r, true, r - 1, now(), now()
				from generate_series(1, ?) r
				""", roots);
		if (childrenPerRoot > 0) {
			jdbc.update("""
					insert into category (parent_id, name, name_key, slug, visible, sort_order, created_at, updated_at)
					select p.id, 'Con ' || p.id || '-' || c, 'con ' || p.id || '-' || c, 'con-' || p.id || '-' || c,
					       true, c - 1, now(), now()
					from category p cross join generate_series(1, ?) c
					where p.parent_id is null
					""", childrenPerRoot);
		}
	}

	long count() {
		return jdbc.queryForObject("select count(*) from category", Long.class);
	}

}
