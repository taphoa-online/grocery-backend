package com.grocery;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.env.Environment;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US4 — kiểm tra sức khoẻ (contracts/health.md, FR-015 … FR-017, SC-006).
 * Dùng container RIÊNG vì test cuối sẽ dừng database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class HealthIT {

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	@Autowired
	Environment env;

	@Test
	@Order(1)
	void allProbesUpAndShowOnlyStatus() throws Exception {
		for (String path : new String[] { "/actuator/health", "/actuator/health/liveness",
				"/actuator/health/readiness" }) {
			HttpResponse<String> r = get(path);
			JsonNode body = JSON.readTree(r.body());

			assertThat(r.statusCode()).as(path).isEqualTo(200);
			assertThat(body.get("status").asString()).as(path).isEqualTo("UP");
			assertThat(body.has("components")).as(path + " không được lộ components: " + r.body()).isFalse();
			assertThat(body.has("details")).as(path + " không được lộ details: " + r.body()).isFalse();
		}
		// Gốc /actuator/health có thêm danh sách TÊN nhóm (liveness, readiness) — không phải thông tin hạ tầng
		assertThat(JSON.readTree(get("/actuator/health").body()).propertyNames()).containsOnly("status", "groups");
		assertThat(JSON.readTree(get("/actuator/health/liveness").body()).propertyNames()).containsExactly("status");
		assertThat(JSON.readTree(get("/actuator/health/readiness").body()).propertyNames()).containsExactly("status");
	}

	@Test
	@Order(2)
	void otherActuatorEndpointsAreHidden() throws Exception {
		// Từ 003: mặc định chặn → chưa đăng nhập nhận 401 trước khi biết endpoint có tồn tại hay không.
		for (String path : new String[] { "/actuator/env", "/actuator/beans", "/actuator/configprops" }) {
			HttpResponse<String> r = get(path);

			assertThat(r.statusCode()).as(path).isEqualTo(401);
			assertThat(JSON.readTree(r.body()).get("code").asString()).as(path).isEqualTo("AUTH_REQUIRED");
		}
	}

	@Test
	@Order(3)
	void databaseDownMakesReadinessDownButLivenessUp() throws Exception {
		POSTGRES.stop();

		long start = System.nanoTime();
		HttpResponse<String> readiness = get("/actuator/health/readiness");
		Duration took = Duration.ofNanos(System.nanoTime() - start);

		assertThat(readiness.statusCode()).isEqualTo(503);
		assertThat(JSON.readTree(readiness.body()).get("status").asString()).isEqualTo("DOWN");
		// SC-006: phát hiện trong lần gọi kế tiếp; thời gian chờ bị chặn bởi connection-timeout (10 giây)
		assertThat(took).isLessThan(Duration.ofSeconds(15));

		assertThat(get("/actuator/health").statusCode()).isEqualTo(503);

		HttpResponse<String> liveness = get("/actuator/health/liveness");
		assertThat(liveness.statusCode()).isEqualTo(200);
		assertThat(JSON.readTree(liveness.body()).get("status").asString()).isEqualTo("UP");
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest
			.newBuilder(URI.create("http://localhost:" + env.getProperty("local.server.port") + path))
			.timeout(Duration.ofSeconds(30))
			.build();
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

}
