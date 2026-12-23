package com.grocery.auth;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
import tools.jackson.databind.JsonNode;

import java.util.List;

import static com.grocery.support.HttpApi.ADMIN_EMAIL;
import static com.grocery.support.HttpApi.ADMIN_PASSWORD;
import static com.grocery.support.HttpApi.AUTH;
import static com.grocery.support.HttpApi.loginBody;
import static org.assertj.core.api.Assertions.assertThat;

/** US1 + US2 — đăng nhập và "tài khoản của tôi" qua HTTP thật (contracts/auth-admin.md). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthLoginIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	AuthTestData data;

	HttpApi api;

	@BeforeEach
	void setUp() {
		data = new AuthTestData(jdbc, encoder);
		data.reset();
		api = newApi();
	}

	HttpApi newApi() {
		return new HttpApi(env.getProperty("local.server.port"));
	}

	Response login(String email, String password) {
		return api.post(AUTH + "/login", loginBody(email, password));
	}

	// ================================================================ US1 — đăng nhập

	@Nested
	class Login {

		@Test
		void normalizesEmailAndReturnsTokenResponse() {
			Response r = login(" Admin@Test.LOCAL\t", ADMIN_PASSWORD).assertStatus(200);

			JsonNode body = r.json();
			assertThat(body.propertyNames()).containsExactlyInAnyOrder("accessToken", "tokenType", "expiresIn",
					"account");
			assertThat(body.get("tokenType").asString()).isEqualTo("Bearer");
			assertThat(body.get("expiresIn").asLong()).isEqualTo(300);
			JsonNode account = body.get("account");
			assertThat(account.propertyNames()).containsExactlyInAnyOrder("email", "displayName", "role");
			assertThat(account.get("email").asString()).isEqualTo(ADMIN_EMAIL);
			assertThat(account.get("displayName").asString()).isEqualTo("Quản trị test");
			assertThat(account.get("role").asString()).isEqualTo("ADMIN");
		}

		@Test
		void setsLockedDownRefreshCookie() {
			Response r = login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200);

			String cookie = r.setCookie("admin_refresh").orElseThrow();
			assertThat(cookie).contains("Path=/api/admin/auth", "HttpOnly", "SameSite=Strict")
				.doesNotContain("Max-Age", "Expires")
				.as("test chạy http nên Secure tắt qua cấu hình").doesNotContain("Secure");
			assertThat(api.cookie("admin_refresh")).hasValueSatisfying(v -> assertThat(v).hasSize(43));
			assertThat(r.body()).doesNotContain(api.cookie("admin_refresh").orElseThrow());
		}

		@Test
		void accessTokenCarriesNoPersonalData() {
			String token = login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200).json().get("accessToken").asString();

			JsonNode header = AuthTestData.jwtPart(token, 0);
			JsonNode claims = AuthTestData.jwtPayload(token);
			assertThat(header.get("alg").asString()).isEqualTo("HS256");
			assertThat(claims.propertyNames()).containsExactlyInAnyOrder("iss", "sub", "role", "sid", "jti", "iat",
					"exp");
			assertThat(claims.get("iss").asString()).isEqualTo("grocery-backend");
			assertThat(claims.get("role").asString()).isEqualTo("ADMIN");
			assertThat(claims.get("exp").asLong() - claims.get("iat").asLong()).isEqualTo(300);
			assertThat(claims.toString()).doesNotContain(ADMIN_EMAIL, "Quản trị");
		}

		@Test
		void everyLoginStartsNewSession() {
			String a = login(ADMIN_EMAIL, ADMIN_PASSWORD).json().get("accessToken").asString();
			String b = newApi().post(AUTH + "/login", loginBody(ADMIN_EMAIL, ADMIN_PASSWORD))
				.json().get("accessToken").asString();

			assertThat(AuthTestData.jwtPayload(a).get("sid")).isNotEqualTo(AuthTestData.jwtPayload(b).get("sid"));
		}

		@Test
		void allFailuresLookIdentical() {
			data.createAccount("tat@test.local", "mat-khau-dung-123", "DISABLED");

			List<Response> failures = List.of(login(ADMIN_EMAIL, "sai-mat-khau"),
					login("khong-ton-tai@test.local", "sai-mat-khau"), login("tat@test.local", "mat-khau-dung-123"));

			for (Response r : failures) {
				r.assertProblem(401, "AUTH_INVALID_CREDENTIALS");
				assertThat(r.json().get("detail").asString()).isEqualTo("Email hoặc mật khẩu không đúng");
				assertThat(r.setCookie("admin_refresh")).isEmpty();
			}
		}

		@Test
		void missingFieldsAreReportedPerField() {
			Response r = api.post(AUTH + "/login", "{}").assertProblem(400, "VALIDATION_FAILED");
			assertThat(r.errorFields()).containsOnly("email", "password");

			Response bad = api.post(AUTH + "/login", loginBody("khong-phai-email", "x".repeat(129)))
				.assertProblem(400, "VALIDATION_FAILED");
			assertThat(bad.errorFields()).containsOnly("email", "password");
		}

		@Test
		void passwordIsNotTrimmed() {
			login(ADMIN_EMAIL, " " + ADMIN_PASSWORD).assertProblem(401, "AUTH_INVALID_CREDENTIALS");
		}

		@Test
		void requiresCsrfHeader() {
			api.withoutCsrfHeader();
			login(ADMIN_EMAIL, ADMIN_PASSWORD).assertProblem(403, "AUTH_CSRF_INVALID");
		}

		@Test
		void logsNeverContainSecrets(CapturedOutput output) {
			Response ok = login(ADMIN_EMAIL, ADMIN_PASSWORD).assertStatus(200);
			login(ADMIN_EMAIL, "mat-khau-sai-bi-mat").assertStatus(401);

			assertThat(output).contains("auth.login.success", "auth.login.failed", "a***@test.local")
				.doesNotContain(ADMIN_PASSWORD, "mat-khau-sai-bi-mat", ok.json().get("accessToken").asString(),
						api.cookie("admin_refresh").orElseThrow(), ADMIN_EMAIL, "Using generated security password");
		}

	}

	// ================================================================ US2 — tài khoản của tôi

	@Nested
	class Me {

		@Test
		void returnsOnlyPublicFields() {
			Response r = api.loginAsAdmin().get(AUTH + "/me").assertStatus(200);

			assertThat(r.json().propertyNames()).containsExactlyInAnyOrder("email", "displayName", "role");
			assertThat(r.json().get("email").asString()).isEqualTo(ADMIN_EMAIL);
			assertThat(r.json().get("role").asString()).isEqualTo("ADMIN");
		}

		@Test
		void withoutTokenRequiresLogin() {
			api.get(AUTH + "/me").assertProblem(401, "AUTH_REQUIRED");
		}

		@Test
		void disabledAccountIsRejected() {
			data.createAccount("phu@test.local", "mat-khau-phu-123", "ACTIVE");
			api.login("phu@test.local", "mat-khau-phu-123");
			data.setStatus("phu@test.local", "DISABLED");

			api.get(AUTH + "/me").assertProblem(401, "AUTH_REQUIRED");
		}

	}

}
