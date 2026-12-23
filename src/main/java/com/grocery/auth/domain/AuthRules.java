package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;

import java.util.Optional;

/**
 * P9 — Quy tắc đăng nhập và đổi mật khẩu (spec FR-006, FR-007, FR-020).
 */
public final class AuthRules {

	public enum LoginOutcome {
		SUCCESS, INVALID_CREDENTIALS
	}

	private AuthRules() {
	}

	/**
	 * Chỉ tài khoản ACTIVE với mật khẩu đúng mới thành công. Email không tồn tại ({@code status == null}), sai
	 * mật khẩu, bị vô hiệu hoá → cùng một kết quả để không lộ email nào có tài khoản (SC-005).
	 */
	public static LoginOutcome loginOutcome(AccountStatus status, boolean passwordMatches) {
		return status == AccountStatus.ACTIVE && passwordMatches ? LoginOutcome.SUCCESS
				: LoginOutcome.INVALID_CREDENTIALS;
	}

	/**
	 * Mật khẩu hiện tại sai được báo trước (kể cả khi mới trùng cũ) để không giúp dò mật khẩu. So sánh chính
	 * xác từng ký tự, không bỏ khoảng trắng, phân biệt hoa thường.
	 */
	public static Optional<AuthErrorCode> checkPasswordChange(boolean currentMatches, String currentRaw,
			String newRaw) {
		if (!currentMatches) {
			return Optional.of(AuthErrorCode.AUTH_CURRENT_PASSWORD_INCORRECT);
		}
		if (newRaw != null && newRaw.equals(currentRaw)) {
			return Optional.of(AuthErrorCode.AUTH_PASSWORD_UNCHANGED);
		}
		return Optional.empty();
	}

}
