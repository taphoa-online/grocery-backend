package com.grocery.order;

import com.grocery.support.HttpApi.Response;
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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Đơn 50 món: đặt dưới 2 giây, và số truy vấn khi xem không tăng theo số món. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderPerfIT {

	private static final String PHONE = "0901234567";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	OrderTestData data;

	Statistics statistics;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		data.products.products(50, data.products.category("do-uong", null, true));
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
	}

	@AfterEach
	void tearDown() {
		statistics.setStatisticsEnabled(false);
	}

	private long queries(Runnable call) {
		statistics.clear();
		call.run();
		return statistics.getPrepareStatementCount();
	}

	@Test
	void largestOrder() {
		OrderClient small = new OrderClient(env.getProperty("local.server.port"), "0907654321").add("sp-1", 1);
		OrderClient large = new OrderClient(env.getProperty("local.server.port"), PHONE);
		for (int i = 1; i <= 50; i++) {
			large.add("sp-" + i, 1);
		}
		assertThat(queries(large::checkout)).as("xem trang thanh toán").isEqualTo(queries(small::checkout));

		Map<String, Object> smallBody = small.body(small.quoteId(), "COD", UUID.randomUUID());
		Map<String, Object> largeBody = large.body(large.quoteId(), "COD", UUID.randomUUID());
		small.place(smallBody).assertStatus(201);
		long start = System.nanoTime();
		Response placed = large.place(largeBody).assertStatus(201);
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
		assertThat(placed.json().get("items").size()).isEqualTo(50);

		assertThat(queries(() -> large.place(largeBody).assertStatus(200))).as("đọc lại đơn")
			.isEqualTo(queries(() -> small.place(smallBody).assertStatus(200)));
	}

}
