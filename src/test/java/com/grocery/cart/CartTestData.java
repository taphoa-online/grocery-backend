package com.grocery.cart;

import com.grocery.product.ProductTestData;
import org.springframework.jdbc.core.JdbcTemplate;

/** Dọn giỏ hàng cùng danh mục, sản phẩm cho integration test. */
final class CartTestData {

	private final JdbcTemplate jdbc;

	final ProductTestData products;

	CartTestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
		this.products = new ProductTestData(jdbc);
	}

	void clear() {
		jdbc.execute("TRUNCATE cart RESTART IDENTITY CASCADE");
		products.clear();
	}

	void setStock(String slug, int quantity) {
		jdbc.update("update inventory set quantity = ? where product_id = (select id from product where slug = ?)",
				quantity, slug);
	}

	long count(String table) {
		return jdbc.queryForObject("select count(*) from " + table, Long.class);
	}

}
