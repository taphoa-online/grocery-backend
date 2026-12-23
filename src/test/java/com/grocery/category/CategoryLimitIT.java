package com.grocery.category;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Giới hạn 500 danh mục (FR-016) và thời gian tải cây ở mức tối đa (SC-005). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CategoryLimitIT {

	static final String ADMIN = "/api/admin/categories";

	static final String PUBLIC = "/api/categories";

	static final Duration MAX_LOAD_TIME = Duration.ofSeconds(1);

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	HttpApi api;

	CategoryTestData data;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new CategoryTestData(jdbc);
		data.clear();
		data.seed(20, 24);
		assertThat(data.count()).isEqualTo(500);
	}

	@Test
	void creatingThe501stIsRejectedUntilOneIsDeleted() {
		Response r = api.post(ADMIN, "{\"name\":\"Mới\"}").assertProblem(422, "CATEGORY_LIMIT_REACHED");
		assertThat(r.json().get("detail").asString()).contains("500");

		long child = jdbc.queryForObject("select max(id) from category where parent_id is not null", Long.class);
		api.delete(ADMIN + "/" + child).assertStatus(204);
		api.post(ADMIN, "{\"name\":\"Mới\"}").assertStatus(201);
	}

	@Test
	void adminTreeOfFiveHundredLoadsWithinOneSecond() {
		assertThat(loadTime(ADMIN)).isLessThan(MAX_LOAD_TIME);
	}

	@Test
	void publicTreeOfFiveHundredLoadsWithinOneSecond() {
		assertThat(loadTime(PUBLIC)).isLessThan(MAX_LOAD_TIME);
	}

	/** Lần gọi đầu làm nóng (JIT, kết nối) — đo lần thứ hai, như người dùng mở trang lần kế tiếp. */
	Duration loadTime(String path) {
		api.get(path).assertStatus(200);
		long start = System.nanoTime();
		Response r = api.get(path).assertStatus(200);
		Duration elapsed = Duration.ofNanos(System.nanoTime() - start);
		assertThat(r.json().size()).isEqualTo(20);
		return elapsed;
	}

}
