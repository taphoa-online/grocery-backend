package com.grocery.auth;

import com.grocery.auth.domain.BootstrapDecision.BootstrapConfig;
import com.grocery.auth.domain.LoginThrottle.ThrottlePolicy;
import com.grocery.auth.domain.SessionPolicy.SessionPolicyConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Cấu hình đăng nhập quản trị {@code grocery.auth.*} (research R14). Giá trị khai báo ở {@code application.yaml};
 * bí mật đọc từ biến môi trường. {@code toString} không bao giờ in khoá hay mật khẩu.
 */
@ConfigurationProperties("grocery.auth")
public record AuthProperties(Jwt jwt, Session session, Cookie cookie, Login login, Cleanup cleanup,
		Bootstrap bootstrap) {

	public AuthProperties {
		jwt = jwt == null ? new Jwt(null, "grocery-backend", Duration.ofMinutes(5)) : jwt;
		session = session == null
				? new Session(Duration.ofMinutes(30), Duration.ofHours(12), Duration.ofSeconds(10)) : session;
		cookie = cookie == null ? new Cookie(true) : cookie;
		login = login == null ? new Login(5, Duration.ofMinutes(15)) : login;
		cleanup = cleanup == null ? new Cleanup(Duration.ofDays(7)) : cleanup;
		bootstrap = bootstrap == null ? new Bootstrap(null, null, null) : bootstrap;
	}

	/** @param secret base64 của ≥ 32 byte ({@code JWT_SECRET}) */
	public record Jwt(String secret, String issuer, Duration accessTtl) {

		@Override
		public String toString() {
			return "Jwt[secret=***, issuer=" + issuer + ", accessTtl=" + accessTtl + "]";
		}

	}

	public record Session(Duration idleTimeout, Duration absoluteTimeout, Duration reuseGrace) {

		public SessionPolicyConfig toPolicy() {
			return new SessionPolicyConfig(idleTimeout, absoluteTimeout, reuseGrace);
		}

	}

	/** @param secure {@code false} chỉ cho local chạy http ({@code AUTH_COOKIE_SECURE}) */
	public record Cookie(boolean secure) {
	}

	public record Login(int maxFailures, Duration lockDuration) {

		public ThrottlePolicy toPolicy() {
			return new ThrottlePolicy(maxFailures, lockDuration);
		}

	}

	/** @param retention giữ phiên / lượt sai đã kết thúc bao lâu trước khi job xoá */
	public record Cleanup(Duration retention) {
	}

	/** Tài khoản quản trị đầu tiên ({@code ADMIN_BOOTSTRAP_*}). */
	public record Bootstrap(String email, String name, String password) {

		public BootstrapConfig toConfig() {
			return new BootstrapConfig(email, name, password);
		}

		@Override
		public String toString() {
			return "Bootstrap[email=" + email + ", name=" + name + ", password=***]";
		}

	}

}
