package com.grocery.auth.domain;

import java.util.Optional;

/**
 * P3 — Chính sách độ dài mật khẩu (spec FR-005). Không cắt khoảng trắng; đếm theo đơn vị UTF-16 giống
 * {@code @Size} để kết quả khớp validate ở DTO.
 */
public final class PasswordPolicy {

	public static final int MIN_LENGTH = 8;

	public static final int MAX_LENGTH = 128;

	public enum Violation {
		REQUIRED, TOO_SHORT, TOO_LONG
	}

	private PasswordPolicy() {
	}

	public static Optional<Violation> check(String password) {
		if (password == null || password.isEmpty()) {
			return Optional.of(Violation.REQUIRED);
		}
		if (password.length() < MIN_LENGTH) {
			return Optional.of(Violation.TOO_SHORT);
		}
		if (password.length() > MAX_LENGTH) {
			return Optional.of(Violation.TOO_LONG);
		}
		return Optional.empty();
	}

}
