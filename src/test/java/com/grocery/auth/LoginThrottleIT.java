package com.grocery.auth;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.MutableClock;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static com.grocery.support.HttpApi.ADMIN_EMAIL;
import static com.grocery.support.HttpApi.ADMIN_PASSWORD;
import static com.grocery.support.HttpApi.AUTH;
import static com.grocery.support.HttpApi.loginBody;
import static org.assertj.core.api.Assertions.assertThat;

/** US5 — tạm khoá đăng nhập sau 5 lần sai liên tiếp, 15 phút (FR-018; research R9). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class LoginThrottleIT {

	private static final String UNKNOWN = "khong-ton-tai@test.local";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	@Autowired
	MutableClock clock;

	@BeforeEach
	void setUp() {
		new AuthTestData(jdbc, encoder).reset();
	}

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	Response login(String email, String password) {
		return new HttpApi(env.getProperty("local.server.port")).post(AUTH + "/login", loginBody(email, password));
	}

	void failTimes(String email, int times) {
		for (int i = 0; i < times; i++) {
			login(email, "sai-mat-khau-" + i).assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		}
	}

	Map<String, Object> attempt(String email) {
		return jdbc.queryForMap("select failed_count, locked_until from admin_login_attempt where email = ?", email);
	}

	long attemptRows(String email) {
		return jdbc.queryForObject("select count(*) from admin_login_attempt where email = ?", Long.class, email);
	}

	@Test
	void successBeforeLimitResetsCounter() {
		failTimes(ADMIN_EMAIL, 4);
		login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200);
		assertThat(attemptRows(ADMIN_EMAIL)).isZero();

		failTimes(ADMIN_EMAIL, 4);
		login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200);
	}

	@Test
	void fiveFailuresLockEvenTheRightPassword() {
		failTimes(ADMIN_EMAIL, 5);

		Response r = login(ADMIN_EMAIL, ADMIN_PASSWORD).assertProblem(429, "AUTH_LOGIN_LOCKED");
		assertThat(retryAfter(r)).isBetween(890L, 900L);
		assertThat(r.json().get("detail").asString()).startsWith("Đăng nhập sai quá nhiều lần")
			.matches(".*\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z.*");

		clock.advance(Duration.ofMinutes(14).plusSeconds(59));
		login(ADMIN_EMAIL, ADMIN_PASSWORD).assertProblem(429, "AUTH_LOGIN_LOCKED");

		clock.advance(Duration.ofSeconds(1));
		login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200);
	}

	@Test
	void unknownEmailIsLockedTheSameWay() {
		failTimes(ADMIN_EMAIL, 5);
		failTimes(UNKNOWN, 5);

		Response known = login(ADMIN_EMAIL, ADMIN_PASSWORD);
		Response unknown = login(UNKNOWN, "bat-ky-mat-khau");

		for (Response r : List.of(known, unknown)) {
			r.assertProblem(429, "AUTH_LOGIN_LOCKED");
			assertThat(retryAfter(r)).isBetween(880L, 900L);
		}
	}

	@Test
	void counterIsPerNormalizedEmail() {
		failTimes(" Admin@Test.LOCAL ", 3);
		failTimes(ADMIN_EMAIL, 2);

		login(ADMIN_EMAIL, ADMIN_PASSWORD).assertProblem(429, "AUTH_LOGIN_LOCKED");
	}

	@Test
	void parallelFailuresAreAllCounted(CapturedOutput output) {
		CountDownLatch start = new CountDownLatch(1);
		List<Integer> statuses;
		try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
			List<CompletableFuture<Integer>> calls = IntStream.range(0, 10)
				.mapToObj(i -> CompletableFuture.supplyAsync(() -> {
					await(start);
					return login(ADMIN_EMAIL, "sai-song-song-" + i).status();
				}, pool))
				.toList();
			start.countDown();
			statuses = calls.stream().map(CompletableFuture::join).toList();
		}
		assertThat(statuses).filteredOn(s -> s == 401).hasSize(5);
		assertThat(statuses).filteredOn(s -> s == 429).hasSize(5);
		assertThat(attempt(ADMIN_EMAIL).get("failed_count")).isEqualTo(0);
		assertThat(attempt(ADMIN_EMAIL).get("locked_until")).isNotNull();
		assertThat(output).contains("auth.login.locked email=a***@test.local").doesNotContain("sai-song-song-");
	}

	/** Giây còn lại tới lúc mở khoá; đếm theo giờ thật nên chậm vài trăm ms có thể ra 899. */
	static long retryAfter(Response r) {
		return Long.parseLong(r.raw().headers().firstValue("Retry-After").orElseThrow());
	}

	private static void await(CountDownLatch latch) {
		try {
			latch.await();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
