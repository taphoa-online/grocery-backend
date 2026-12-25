package com.grocery.order;

import com.grocery.order.Order.Money;
import com.grocery.order.Order.Recipient;
import com.grocery.product.ProductTestData;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

/** Dọn đơn hàng, giỏ hàng cùng danh mục, sản phẩm cho integration test. */
final class OrderTestData {

	static final Recipient RECIPIENT = new Recipient("Nguyễn Văn A", "0901234567", "12 Lê Lợi", "Phường Bến Thành",
			"TP. Hồ Chí Minh", null);

	private final JdbcTemplate jdbc;

	final ProductTestData products;

	OrderTestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
		this.products = new ProductTestData(jdbc);
	}

	void clear() {
		jdbc.execute("TRUNCATE orders, cart RESTART IDENTITY CASCADE");
		products.clear();
	}

	long count(String table) {
		return jdbc.queryForObject("select count(*) from " + table, Long.class);
	}

	int stock(long productId) {
		return jdbc.queryForObject("select quantity from inventory where product_id = ?", Integer.class, productId);
	}

	static Order order(String code, Money money) {
		return new Order(code, RECIPIENT, money, null, UUID.randomUUID(), code.toLowerCase(),
				Instant.parse("2026-12-24T08:00:00Z"));
	}

}
