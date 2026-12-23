package com.grocery.auth.domain;

/**
 * P11 — Chống CSRF cho các endpoint dùng cookie ({@code /login}, {@code /refresh}, {@code /logout}): bắt buộc
 * header tuỳ chỉnh mà trang web khác origin không gửi được khi không có CORS (research R4).
 */
public final class CsrfGuard {

	public static final String HEADER = "X-Requested-With";

	private CsrfGuard() {
	}

	public static boolean allowed(String headerValue) {
		return headerValue != null && !headerValue.isBlank();
	}

}
