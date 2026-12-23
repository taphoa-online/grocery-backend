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

import static com.grocery.support.HttpApi.AUTH;
import static org.assertj.core.api.Assertions.assertThat;

/** US2 — đăng xuất (FR-007, FR-008; contracts/auth-admin.md). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class LogoutIT {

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

	HttpApi newApi() {
		return new HttpApi(env.getProperty("local.server.port"));
	}

	@Test
	void logoutClearsCookieAndKillsRefreshToken() {
		HttpApi api = newApi().loginAsAdmin();
		String refreshToken = api.cookie("admin_refresh").orElseThrow();

		Response r = api.post(AUTH + "/logout", null).assertStatus(204);

		assertThat(r.setCookie("admin_refresh")).hasValueSatisfying(
				c -> assertThat(c).startsWith("admin_refresh=;").contains("Max-Age=0", "Path=/api/admin/auth"));
		assertThat(api.cookie("admin_refresh")).isEmpty();

		api.setCookie("admin_refresh", refreshToken);
		api.refresh().assertProblem(401, "AUTH_REQUIRED");
	}

	@Test
	void logoutEndsOnlyThisSession() {
		HttpApi a = newApi().loginAsAdmin();
		HttpApi b = newApi().loginAsAdmin();

		a.post(AUTH + "/logout", null).assertStatus(204);

		b.refresh().assertStatus(200);
	}

	@Test
	void logoutIsIdempotent() {
		newApi().post(AUTH + "/logout", null).assertStatus(204);
		newApi().setCookie("admin_refresh", "rac").post(AUTH + "/logout", null).assertStatus(204);
		newApi().setCookie("admin_refresh", "A".repeat(43)).post(AUTH + "/logout", null).assertStatus(204);
	}

	@Test
	void requiresCsrfHeader() {
		newApi().loginAsAdmin().withoutCsrfHeader().post(AUTH + "/logout", null)
			.assertProblem(403, "AUTH_CSRF_INVALID");
	}

	@Test
	void accessTokenDiesWithinFiveMinutesAfterLogout() {
		HttpApi api = newApi().loginAsAdmin();
		api.post(AUTH + "/logout", null).assertStatus(204);

		// Thu hồi trễ: access token đã phát vẫn dùng được tới khi hết hạn (research R6).
		api.get("/api/admin/categories").assertStatus(200);

		clock.advance(Duration.ofMinutes(5));
		api.get("/api/admin/categories").assertProblem(401, "AUTH_TOKEN_EXPIRED");
	}

	@Test
	void logsSessionWithoutTokens(CapturedOutput output) {
		HttpApi api = newApi().loginAsAdmin();
		String refreshToken = api.cookie("admin_refresh").orElseThrow();

		api.post(AUTH + "/logout", null).assertStatus(204);

		assertThat(output).contains("auth.logout sid=").doesNotContain(refreshToken, api.accessToken());
	}

}
