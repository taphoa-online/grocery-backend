package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;
import com.grocery.auth.domain.TokenTime.TokenTimeResult;

/**
 * P7 — Chọn mã lỗi cho các lỗi do tầng bảo mật phát hiện (research R5, R6). Không bao giờ lộ lý do chi
 * tiết (chữ ký sai, sai issuer...): mọi thứ không phải "hết hạn" đều là {@code AUTH_REQUIRED}.
 */
public final class AuthErrors {

	/** Mã lỗi validator JWT gắn khi thẻ chỉ hết hạn (khác mọi lỗi khác). */
	public static final String TOKEN_EXPIRED_ERROR = "token_expired";

	private AuthErrors() {
	}

	public static AuthErrorCode forTokenTime(TokenTimeResult result) {
		if (result == TokenTimeResult.VALID) {
			throw new IllegalArgumentException("Thẻ hợp lệ không phải lỗi");
		}
		return result == TokenTimeResult.EXPIRED ? AuthErrorCode.AUTH_TOKEN_EXPIRED : AuthErrorCode.AUTH_REQUIRED;
	}

	/** @param errorCode mã lỗi OAuth2 của lần xác thực thất bại; null khi không có thẻ */
	public static AuthErrorCode forAuthenticationFailure(String errorCode) {
		return TOKEN_EXPIRED_ERROR.equals(errorCode) ? AuthErrorCode.AUTH_TOKEN_EXPIRED : AuthErrorCode.AUTH_REQUIRED;
	}

	public static AuthErrorCode forAccessDenied() {
		return AuthErrorCode.AUTH_FORBIDDEN;
	}

	public static AuthErrorCode forMissingCsrfHeader() {
		return AuthErrorCode.AUTH_CSRF_INVALID;
	}

}
