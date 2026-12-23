package com.grocery.product;

import org.springframework.jdbc.core.JdbcTemplate;

/** Seed / dọn danh mục, sản phẩm, tồn kho trực tiếp bằng SQL cho integration test. */
public final class ProductTestData {

	private final JdbcTemplate jdbc;

	public ProductTestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Xoá mọi danh mục, sản phẩm, tồn kho, dòng ảnh; số SKU tự sinh đếm lại từ 1. */
	public void clear() {
		jdbc.execute("TRUNCATE category RESTART IDENTITY CASCADE");
		jdbc.execute("ALTER SEQUENCE product_sku_seq RESTART");
	}

	public long category(String slug, Long parentId, boolean visible) {
		return jdbc.queryForObject("""
				insert into category (parent_id, name, name_key, slug, visible, sort_order, created_at, updated_at)
				values (?, ?, ?, ?, ?, 0, now(), now()) returning id
				""", Long.class, parentId, slug, slug, slug, visible);
	}

	/** Sản phẩm giá 10.000đ; tên, slug, SKU lấy từ {@code slug} (chữ thường ASCII, duy nhất). */
	public long product(String slug, long categoryId, boolean visible, int quantity) {
		long id = jdbc.queryForObject("""
				insert into product (category_id, name, name_key, slug, unit, sku, price, visible, search_text,
				                     created_at, updated_at)
				values (?, ?, ?, ?, 'gói', upper(?), 10000, ?, ?, now(), now()) returning id
				""", Long.class, categoryId, slug, slug, slug, slug, visible, slug + "\n" + slug);
		jdbc.update("insert into inventory (product_id, quantity, updated_at) values (?, ?, now())", id, quantity);
		return id;
	}

	/** Chèn nhanh {@code count} sản phẩm đang hiện ({@code sp-1}, {@code sp-2}…), chia đều vào các danh mục. */
	public void products(int count, long... categoryIds) {
		Long[] ids = java.util.Arrays.stream(categoryIds).boxed().toArray(Long[]::new);
		jdbc.update(con -> {
			var ps = con.prepareStatement("""
					insert into product (category_id, name, name_key, slug, unit, sku, price, visible, search_text,
					                     created_at, updated_at)
					select (?::bigint[])[1 + n % ?], 'Sản phẩm ' || n, 'sản phẩm ' || n, 'sp-' || n, 'gói', 'S-' || n,
					       10000, true, 'san pham ' || n || E'\\ns-' || n, now(), now()
					from generate_series(1, ?) n
					""");
			ps.setArray(1, con.createArrayOf("bigint", ids));
			ps.setInt(2, ids.length);
			ps.setInt(3, count);
			return ps;
		});
		jdbc.update("""
				insert into inventory (product_id, quantity, updated_at)
				select id, 5, now() from product on conflict do nothing
				""");
	}

	public long count() {
		return jdbc.queryForObject("select count(*) from product", Long.class);
	}

}
