package com.grocery.product;

import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** SC-004 — 10.000 sản phẩm: mỗi trang dưới 1 giây và số truy vấn không tăng theo cỡ trang (không N+1). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductListPerfIT {

	private static final int TOTAL = 10_000;

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	HttpApi api;

	ProductTestData data;

	Statistics statistics;

	@BeforeEach
	void setUp() {
		api = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
		data = new ProductTestData(jdbc);
		data.clear();
		long root = data.category("do-uong", null, true);
		data.products(TOTAL, root, data.category("nuoc-ngot", root, true), data.category("tra", root, true));
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
	}

	@AfterEach
	void tearDown() {
		statistics.setStatisticsEnabled(false);
		data.clear();
	}

	@Test
	void everyPageLoadsWithinOneSecond() {
		for (String path : List.of("/api/admin/products?size=100", "/api/admin/products?size=100&page=100",
				"/api/admin/products?size=100&q=ham%209999", "/api/categories/do-uong/products?size=100",
				"/api/categories/do-uong/products?size=100&page=100", "/api/products/sp-5000")) {
			long start = System.nanoTime();
			api.get(path).assertStatus(200);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).as(path).isLessThan(Duration.ofSeconds(1));
		}
		assertThat(api.get("/api/admin/products?q=ham%209999").json().get("totalItems").asLong()).isEqualTo(1);
		assertThat(api.get("/api/categories/do-uong/products").json().get("totalItems").asLong()).isEqualTo(TOTAL);
	}

	@Test
	void queryCountDoesNotGrowWithPageSize() {
		for (String path : List.of("/api/admin/products?size=", "/api/categories/do-uong/products?size=")) {
			assertThat(queriesFor(path + 100)).as(path).isEqualTo(queriesFor(path + 5)).isPositive();
		}
	}

	private long queriesFor(String path) {
		statistics.clear();
		api.get(path).assertStatus(200);
		return statistics.getPrepareStatementCount();
	}

}
