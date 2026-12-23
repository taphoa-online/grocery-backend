package com.grocery.auth;

import com.grocery.support.HttpApi;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Seed / dọn dữ liệu đăng nhập trực tiếp bằng SQL cho integration test. */
final class AuthTestData {

	private final JdbcTemplate jdbc;

	private final PasswordEncoder encoder;

	AuthTestData(JdbcTemplate jdbc, PasswordEncoder encoder) {
		this.jdbc = jdbc;
		this.encoder = encoder;
	}

	/** Xoá mọi phiên, lượt sai và tài khoản phụ; giữ tài khoản bootstrap của test ở trạng thái ACTIVE. */
	void reset() {
		jdbc.update("delete from admin_auth_session");
		jdbc.update("delete from admin_login_attempt");
		jdbc.update("delete from admin_account where email <> ?", HttpApi.ADMIN_EMAIL);
		jdbc.update("update admin_account set status = 'ACTIVE' where email = ?", HttpApi.ADMIN_EMAIL);
	}

	void createAccount(String email, String password, String status) {
		jdbc.update("""
				insert into admin_account (email, display_name, password_hash, role, status, password_changed_at,
				                           created_at, updated_at)
				values (?, 'Phụ', ?, 'ADMIN', ?, now(), now(), now())
				""", email, encoder.encode(password), status);
	}

	void setStatus(String email, String status) {
		jdbc.update("update admin_account set status = ? where email = ?", status, email);
	}

	String revokeReason(String sessionId) {
		return jdbc.queryForObject("select revoke_reason from admin_auth_session where id = ?::uuid", String.class,
				sessionId);
	}

	/** Phần payload của JWT (không kiểm chữ ký). */
	static JsonNode jwtPayload(String token) {
		return jwtPart(token, 1);
	}

	static JsonNode jwtPart(String token, int index) {
		String part = token.split("\\.")[index];
		return HttpApi.JSON.readTree(new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8));
	}

}
