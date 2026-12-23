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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static com.grocery.support.HttpApi.AUTH;
import static org.assertj.core.api.Assertions.assertThat;

/** US2 — gia hạn phiên bằng refresh token xoay vòng (FR-005, FR-006, FR-009; research R6). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class RefreshTokenIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	@Autowired
	MutableClock clock;

	AuthTestData data;

	@BeforeEach
	void setUp() {
		data = new AuthTestData(jdbc, encoder);
		data.reset();
	}

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	HttpApi newApi() {
		return new HttpApi(env.getProperty("local.server.port"));
	}

	static String sid(HttpApi api) {
		return AuthTestData.jwtPayload(api.accessToken()).get("sid").asString();
	}

	@Test
	void refreshRotatesTokenAndKeepsSession() {
		HttpApi api = newApi().loginAsAdmin();
		String firstCookie = api.cookie("admin_refresh").orElseThrow();
		String firstAccess = api.accessToken();
		String sid = sid(api);

		Response r = api.refresh().assertStatus(200);

		assertThat(r.json().propertyNames()).containsExactlyInAnyOrder("accessToken", "tokenType", "expiresIn",
				"account");
		assertThat(r.setCookie("admin_refresh")).isPresent();
		assertThat(api.cookie("admin_refresh")).isPresent().get().isNotEqualTo(firstCookie);
		assertThat(api.accessToken()).isNotEqualTo(firstAccess);
		assertThat(sid(api)).isEqualTo(sid);
		api.get("/api/admin/categories").assertStatus(200);
	}

	@Test
	void expiredAccessTokenIsRenewedEvenIfSentAlong() {
		HttpApi api = newApi().loginAsAdmin();

		clock.advance(Duration.ofMinutes(5));
		api.get("/api/admin/categories").assertProblem(401, "AUTH_TOKEN_EXPIRED");

		// HttpApi vẫn gắn access token đã hết hạn vào /refresh — không được làm hỏng việc gia hạn.
		api.refresh().assertStatus(200);
		api.get("/api/admin/categories").assertStatus(200);
	}

	@Test
	void idleSessionExpiresAfter30Minutes() {
		HttpApi api = newApi().loginAsAdmin();

		clock.advance(Duration.ofMinutes(29).plusSeconds(59));
		api.refresh().assertStatus(200);

		clock.advance(Duration.ofMinutes(30));
		Response r = api.refresh().assertProblem(401, "AUTH_SESSION_EXPIRED");
		assertThat(r.setCookie("admin_refresh")).hasValueSatisfying(c -> assertThat(c).contains("Max-Age=0"));
	}

	@Test
	void sessionEndsAfter12HoursEvenWhenActive() {
		HttpApi api = newApi().loginAsAdmin();
		Duration elapsed = Duration.ZERO;
		Response last;
		do {
			clock.advance(Duration.ofMinutes(29));
			elapsed = elapsed.plusMinutes(29);
			last = api.refresh();
		}
		while (last.status() == 200 && elapsed.compareTo(Duration.ofHours(13)) < 0);

		last.assertProblem(401, "AUTH_SESSION_EXPIRED");
		assertThat(elapsed).isGreaterThanOrEqualTo(Duration.ofHours(12)).isLessThan(Duration.ofHours(12).plusMinutes(29));
	}

	@Test
	void reuseWithinGraceAsksToRetry() {
		HttpApi api = newApi().loginAsAdmin();
		String oldCookie = api.cookie("admin_refresh").orElseThrow();
		api.refresh().assertStatus(200);
		String newCookie = api.cookie("admin_refresh").orElseThrow();

		clock.advance(Duration.ofSeconds(9));
		HttpApi otherTab = newApi().setCookie("admin_refresh", oldCookie);
		otherTab.refresh().assertProblem(409, "AUTH_REFRESH_RETRY");

		api.setCookie("admin_refresh", newCookie);
		api.refresh().assertStatus(200);
	}

	@Test
	void reuseAfterGraceRevokesWholeSession(CapturedOutput output) {
		HttpApi api = newApi().loginAsAdmin();
		String sid = sid(api);
		String oldCookie = api.cookie("admin_refresh").orElseThrow();
		api.refresh().assertStatus(200);
		String newCookie = api.cookie("admin_refresh").orElseThrow();

		clock.advance(Duration.ofSeconds(10));
		HttpApi attacker = newApi().setCookie("admin_refresh", oldCookie);
		attacker.refresh().assertProblem(401, "AUTH_REQUIRED");

		assertThat(data.revokeReason(sid)).isEqualTo("REUSE_DETECTED");
		api.setCookie("admin_refresh", newCookie);
		api.refresh().assertProblem(401, "AUTH_REQUIRED");
		assertThat(output).contains("auth.refresh.reuse_detected sid=" + sid).doesNotContain(oldCookie, newCookie);
	}

	@Test
	void parallelRefreshesYieldOneWinner() {
		HttpApi api = newApi().loginAsAdmin();
		String cookie = api.cookie("admin_refresh").orElseThrow();
		HttpApi tabA = newApi().setCookie("admin_refresh", cookie);
		HttpApi tabB = newApi().setCookie("admin_refresh", cookie);
		CountDownLatch start = new CountDownLatch(1);

		List<CompletableFuture<Integer>> calls = List.of(tabA, tabB).stream()
			.map(tab -> CompletableFuture.supplyAsync(() -> {
				await(start);
				return tab.refresh().status();
			}))
			.toList();
		start.countDown();

		assertThat(calls.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(200, 409);
	}

	@Test
	void disabledAccountCannotRefreshButTokenLivesUntilExpiry() {
		data.createAccount("phu@test.local", "mat-khau-phu-123", "ACTIVE");
		HttpApi api = newApi().login("phu@test.local", "mat-khau-phu-123");
		data.setStatus("phu@test.local", "DISABLED");

		api.refresh().assertProblem(401, "AUTH_REQUIRED");
		api.get("/api/admin/categories").assertStatus(200);

		clock.advance(Duration.ofMinutes(5));
		api.get("/api/admin/categories").assertProblem(401, "AUTH_TOKEN_EXPIRED");
	}

	@Test
	void missingOrGarbageCookieRequiresLogin() {
		newApi().refresh().assertProblem(401, "AUTH_REQUIRED");
		newApi().setCookie("admin_refresh", "rac").refresh().assertProblem(401, "AUTH_REQUIRED");
		newApi().setCookie("admin_refresh", "A".repeat(43)).refresh().assertProblem(401, "AUTH_REQUIRED");
	}

	@Test
	void requiresCsrfHeader() {
		newApi().loginAsAdmin().withoutCsrfHeader().refresh().assertProblem(403, "AUTH_CSRF_INVALID");
	}

	@Test
	void logsNeverContainTokens(CapturedOutput output) {
		HttpApi api = newApi().loginAsAdmin();
		String oldCookie = api.cookie("admin_refresh").orElseThrow();
		String oldAccess = api.accessToken();
		api.refresh().assertStatus(200);

		assertThat(output).contains("auth.refresh sid=" + sid(api))
			.doesNotContain(oldCookie, api.cookie("admin_refresh").orElseThrow(), oldAccess, api.accessToken());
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
