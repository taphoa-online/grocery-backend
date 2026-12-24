package com.grocery.cart;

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

import static org.assertj.core.api.Assertions.assertThat;

/** Giỏ đầy 50 món: dưới 1 giây và số truy vấn không tăng theo số món (không N+1). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class CartPerfIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	CartTestData data;

	CartClient client;

	Statistics statistics;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		data.products.products(50, data.products.category("do-uong", null, true));
		client = new CartClient(env.getProperty("local.server.port"));
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
	}

	@AfterEach
	void tearDown() {
		statistics.setStatisticsEnabled(false);
		data.clear();
	}

	@Test
	void fullCartIsFastWithFixedNumberOfQueries() {
		client.add("sp-1", 1).assertStatus(200);
		long viewOne = queries(client::get);
		long setOne = queries(() -> client.set("sp-1", 2));
		for (int i = 2; i <= 50; i++) {
			client.add("sp-" + i, 1).assertStatus(200);
		}

		long start = System.nanoTime();
		assertThat(client.get().json().get("itemCount").asInt()).isEqualTo(50);
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
		assertThat(queries(client::get)).isEqualTo(viewOne).isEqualTo(6);
		assertThat(queries(() -> client.set("sp-1", 3))).isEqualTo(setOne);
	}

	private long queries(Runnable call) {
		statistics.clear();
		call.run();
		return statistics.getPrepareStatementCount();
	}

}
