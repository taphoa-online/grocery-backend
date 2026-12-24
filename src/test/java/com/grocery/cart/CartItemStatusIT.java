package com.grocery.cart;

import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Giỏ luôn phản ánh giá, tồn kho, trạng thái hiện của sản phẩm tại lúc xem. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CartItemStatusIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	CartTestData data;

	CartClient client;

	long coca;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		data.products.product("pepsi", category, true, 10);
		client = new CartClient(env.getProperty("local.server.port"));
		client.add("coca", 3).assertStatus(200);
		client.add("pepsi", 1).assertStatus(200);
	}

	/** Coca trong giỏ có trạng thái cho trước; chỉ tính tiền khi mua được. */
	private JsonNode assertCoca(String status, long subtotal) {
		Response cart = client.get().assertStatus(200);
		JsonNode item = cart.json().get("items").get(0);
		assertThat(item.get("slug").asString()).isEqualTo("coca");
		assertThat(item.get("quantity").asInt()).isEqualTo(3);
		assertThat(item.get("status").asString()).isEqualTo(status);
		assertThat(item.get("lineTotal").isNull()).isEqualTo(!status.equals("AVAILABLE"));
		assertThat(cart.json().get("subtotal").asLong()).isEqualTo(subtotal);
		assertThat(cart.json().get("readyToCheckout").asBoolean()).isEqualTo(status.equals("AVAILABLE"));
		return item;
	}

	@Test
	void stockChangesShowUp() {
		assertCoca("AVAILABLE", 40_000);
		data.setStock("coca", 2);
		JsonNode item = assertCoca("INSUFFICIENT_STOCK", 10_000);
		assertThat(item.get("price").asLong()).isEqualTo(10_000);
		assertThat(item.toString()).as("không lộ số tồn, id, SKU").doesNotContain("stock\"", "\"id\"", "sku");
		data.setStock("coca", 0);
		assertCoca("OUT_OF_STOCK", 10_000);
		data.setStock("coca", 3);
		assertCoca("AVAILABLE", 40_000);
	}

	@Test
	void hiddenProductStaysWithWarningAndComesBack() {
		jdbc.update("update product set visible = false where id = ?", coca);
		assertThat(assertCoca("UNAVAILABLE", 10_000).get("price").isNull()).isTrue();

		jdbc.update("update product set visible = true where id = ?", coca);
		assertCoca("AVAILABLE", 40_000);
	}

	@Test
	void hidingParentCategoryHidesItemsInItsChildren() {
		long child = data.products.category("nuoc-ngot",
				jdbc.queryForObject("select id from category where slug = 'do-uong'", Long.class), true);
		jdbc.update("update product set category_id = ? where id = ?", child, coca);
		assertCoca("AVAILABLE", 40_000);

		jdbc.update("update category set visible = false where slug = 'do-uong'");
		assertCoca("UNAVAILABLE", 0);
	}

	@Test
	void newPriceIsUsedAndOldOneShownUntilCustomerChangesItem() {
		jdbc.update("update product set price = 12000 where id = ?", coca);
		JsonNode item = assertCoca("AVAILABLE", 46_000);
		assertThat(item.get("price").asLong()).isEqualTo(12_000);
		assertThat(item.get("previousPrice").asLong()).isEqualTo(10_000);

		item = client.set("coca", 3).assertStatus(200).json().get("items").get(0);
		assertThat(item.get("previousPrice").isNull()).isTrue();

		jdbc.update("update product set price = 13000 where id = ?", coca);
		item = client.add("coca", 1).assertStatus(200).json().get("items").get(0);
		assertThat(item.get("previousPrice").isNull()).isTrue();
	}

	@Test
	void deletedProductDisappears() {
		jdbc.update("delete from product where id = ?", coca);

		JsonNode cart = client.get().assertStatus(200).json();
		assertThat(cart.get("itemCount").asInt()).isEqualTo(1);
		assertThat(cart.get("readyToCheckout").asBoolean()).isTrue();
	}

	@Test
	void coverImageIsShown() {
		jdbc.update("""
				insert into product_image (product_id, file_name, size_bytes, sort_order, created_at)
				values (?, '0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg', 10, 0, now())
				""", coca);

		assertThat(client.get().json().get("items").get(0).get("imageUrl").asString())
			.isEqualTo("/api/images/0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg");
	}

}
