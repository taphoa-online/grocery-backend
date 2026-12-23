package com.grocery.auth;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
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

import static com.grocery.support.HttpApi.AUTH;
import static com.grocery.support.HttpApi.JSON;
import static com.grocery.support.HttpApi.loginBody;
import static org.assertj.core.api.Assertions.assertThat;

/** US6 — đổi mật khẩu (FR-019, FR-020; contracts/auth-admin.md). Dùng tài khoản phụ để không ảnh hưởng IT khác. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class ChangePasswordIT {

	private static final String EMAIL = "doi-mk@test.local";

	private static final String OLD = "mat-khau-cu-123";

	private static final String NEW = "mat-khau-moi-456";

	private static final String PASSWORD = AUTH + "/password";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	@BeforeEach
	void setUp() {
		AuthTestData data = new AuthTestData(jdbc, encoder);
		data.reset();
		data.createAccount(EMAIL, OLD, "ACTIVE");
	}

	HttpApi newApi() {
		return new HttpApi(env.getProperty("local.server.port"));
	}

	static String body(String current, String next) {
		return "{\"currentPassword\":" + JSON.writeValueAsString(current) + ",\"newPassword\":"
				+ JSON.writeValueAsString(next) + "}";
	}

	Response tryLogin(String password) {
		return newApi().post(AUTH + "/login", loginBody(EMAIL, password));
	}

	@Test
	void changeKeepsThisSessionAndEndsOthers() {
		HttpApi a = newApi().login(EMAIL, OLD);
		HttpApi b = newApi().login(EMAIL, OLD);

		a.put(PASSWORD, body(OLD, NEW)).assertStatus(204);

		tryLogin(OLD).assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		tryLogin(NEW).assertStatus(200);
		a.refresh().assertStatus(200);
		b.refresh().assertProblem(401, "AUTH_REQUIRED");
		assertThat(jdbc.queryForList("select revoke_reason from admin_auth_session where revoked_at is not null",
				String.class)).containsExactly("PASSWORD_CHANGED");
	}

	@Test
	void wrongCurrentPasswordCountsTowardsLock() {
		HttpApi api = newApi().login(EMAIL, OLD);

		for (int i = 0; i < 5; i++) {
			api.put(PASSWORD, body("sai-" + i, NEW)).assertProblem(422, "AUTH_CURRENT_PASSWORD_INCORRECT");
		}

		api.put(PASSWORD, body(OLD, NEW)).assertProblem(429, "AUTH_LOGIN_LOCKED");
		tryLogin(OLD).assertProblem(429, "AUTH_LOGIN_LOCKED");
	}

	@Test
	void successfulChangeResetsCounter() {
		HttpApi api = newApi().login(EMAIL, OLD);
		for (int i = 0; i < 4; i++) {
			tryLogin("sai-" + i).assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		}

		api.put(PASSWORD, body(OLD, NEW)).assertStatus(204);

		for (int i = 0; i < 4; i++) {
			tryLogin("sai-lan-hai-" + i).assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		}
		tryLogin(NEW).assertStatus(200);
	}

	@Test
	void samePasswordIsRejected() {
		newApi().login(EMAIL, OLD).put(PASSWORD, body(OLD, OLD)).assertProblem(422, "AUTH_PASSWORD_UNCHANGED");
	}

	@Test
	void newPasswordLengthIsValidatedPerField() {
		HttpApi api = newApi().login(EMAIL, OLD);

		assertThat(api.put(PASSWORD, body(OLD, "1234567")).assertProblem(400, "VALIDATION_FAILED").errorFields())
			.containsOnly("newPassword");
		assertThat(api.put(PASSWORD, body(OLD, "x".repeat(129))).assertProblem(400, "VALIDATION_FAILED")
			.errorFields()).containsOnly("newPassword");
		assertThat(api.put(PASSWORD, "{}").assertProblem(400, "VALIDATION_FAILED").errorFields())
			.containsOnly("currentPassword", "newPassword");
	}

	@Test
	void spacesAreKeptAsPartOfPassword() {
		newApi().login(EMAIL, OLD).put(PASSWORD, body(OLD, "  co khoang trang  ")).assertStatus(204);

		tryLogin("co khoang trang").assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		tryLogin("  co khoang trang  ").assertStatus(200);
	}

	@Test
	void requiresLogin() {
		newApi().put(PASSWORD, body(OLD, NEW)).assertProblem(401, "AUTH_REQUIRED");
	}

	@Test
	void logsNeverContainPasswords(CapturedOutput output) {
		HttpApi api = newApi().login(EMAIL, OLD);
		api.put(PASSWORD, body("mat-khau-doan-sai", NEW)).assertStatus(422);
		api.put(PASSWORD, body(OLD, NEW)).assertStatus(204);

		assertThat(output).contains("auth.password.changed").doesNotContain(OLD, NEW, "mat-khau-doan-sai");
	}

}
