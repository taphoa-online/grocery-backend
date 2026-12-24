package com.grocery.cart;

import com.grocery.common.security.SecretTokens;
import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ràng buộc của hai bảng giỏ hàng (V6), nhất là việc giỏ không cản trở xoá sản phẩm. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CartSchemaIT {

	private static final Instant NOW = Instant.parse("2026-12-24T08:00:00Z");

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	CartRepository carts;

	@Autowired
	CartItemRepository items;

	CartTestData data;

	long coca;

	long pepsi;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		pepsi = data.products.product("pepsi", category, true, 10);
	}

	private long cart(String token) {
		return carts.saveAndFlush(new Cart(SecretTokens.hash(token), NOW.plusSeconds(1), NOW)).getId();
	}

	private void add(long cartId, long productId, int quantity, long price) {
		items.saveAndFlush(new CartItem(cartId, productId, quantity, price, UUID.randomUUID(), NOW));
	}

	@Test
	void deletingProductInCmsRemovesItFromEveryCart() {
		long a = cart("a");
		long b = cart("b");
		add(a, coca, 1, 10_000);
		add(a, pepsi, 1, 10_000);
		add(b, coca, 2, 10_000);

		new HttpApi(env.getProperty("local.server.port")).loginAsAdmin()
			.delete("/api/admin/products/" + coca)
			.assertStatus(204);

		assertThat(jdbc.queryForList("select product_id from cart_item", Long.class)).containsExactly(pepsi);
		assertThat(data.count("cart")).isEqualTo(2);
	}

	@Test
	void deletingCartRemovesItsItemsOnly() {
		long a = cart("a");
		long b = cart("b");
		add(a, coca, 1, 10_000);
		add(b, coca, 1, 10_000);

		carts.deleteById(a);

		assertThat(jdbc.queryForList("select cart_id from cart_item", Long.class)).containsExactly(b);
		assertThat(data.products.count()).isEqualTo(2);
	}

	@Test
	void sameProductTwiceOrSameTokenTwiceIsRejected() {
		long a = cart("a");
		add(a, coca, 1, 10_000);

		assertViolates("uq_cart_item_product", () -> add(a, coca, 1, 10_000));
		assertViolates("uq_cart_token_hash", () -> cart("a"));
	}

	@Test
	void invalidValuesAreRejected() {
		long a = cart("a");

		assertViolates("ck_cart_item_quantity", () -> add(a, coca, 0, 10_000));
		assertViolates("ck_cart_item_price", () -> add(a, coca, 1, 0));
		assertViolates("fk_cart_item_product", () -> add(a, 999, 1, 10_000));
		assertViolates("ck_cart_token_hash_format",
				() -> carts.saveAndFlush(new Cart("Z".repeat(64), NOW.plusSeconds(1), NOW)));
		assertViolates("ck_cart_expires_at", () -> carts.saveAndFlush(new Cart(SecretTokens.hash("b"), NOW, NOW)));
	}

	/** Xoá sản phẩm và dọn giỏ phải tìm được dòng bằng index, không quét cả bảng. */
	@Test
	void lookupColumnsAreIndexed() {
		assertThat(jdbc.queryForList("select indexname from pg_indexes where tablename in ('cart', 'cart_item')",
				String.class))
			.contains("ix_cart_expires_at", "ix_cart_item_product", "uq_cart_item_product", "uq_cart_token_hash");
	}

	private static void assertViolates(String constraint, Runnable write) {
		assertThatThrownBy(write::run).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining(constraint);
	}

}
