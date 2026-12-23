package com.grocery.product.image;

import com.grocery.product.ProductTestData;
import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** Kho ảnh không kết nối được (cấu hình test mặc định): chỉ phần ảnh lỗi, bán hàng vẫn chạy. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ImageStoreDownIT {

	static final String FILE = "0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	long coca;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		ProductTestData data = new ProductTestData(jdbc);
		data.clear();
		coca = data.product("coca", data.category("do-uong", null, true), true, 1);
	}

	long imageRows() {
		return jdbc.queryForObject("select count(*) from product_image", Long.class);
	}

	void seedImage() {
		jdbc.update("""
				insert into product_image (product_id, file_name, size_bytes, sort_order, created_at)
				values (?, ?, 10, 0, now())
				""", coca, FILE);
	}

	@Test
	void appIsReadyAndProductsStillWork() {
		seedImage();

		api.get("/actuator/health/readiness").assertStatus(200);
		assertThat(api.get("/api/products/coca").assertStatus(200).json().get("images").get(0).asString())
			.isEqualTo("/api/images/" + FILE);
	}

	@Test
	void uploadFailsWithoutLeavingARow() {
		api.upload("/api/admin/products/" + coca + "/images", "file", "a.jpg", "image/jpeg", TestImages.JPEG)
			.assertProblem(503, "PRODUCT_IMAGE_STORE_UNAVAILABLE");
		assertThat(imageRows()).isZero();
	}

	@Test
	void viewingFails() {
		api.get("/api/images/" + FILE).assertProblem(503, "PRODUCT_IMAGE_STORE_UNAVAILABLE");
	}

	@Test
	void removingImageAndProductStillSucceed() {
		seedImage();
		long id = jdbc.queryForObject("select id from product_image", Long.class);
		api.delete("/api/admin/products/" + coca + "/images/" + id).assertStatus(204);

		seedImage();
		api.delete("/api/admin/products/" + coca).assertStatus(204);
		assertThat(imageRows()).isZero();
	}

}
