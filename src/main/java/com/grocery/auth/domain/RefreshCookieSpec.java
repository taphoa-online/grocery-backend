package com.grocery.auth.domain;

/**
 * P11 — Thuộc tính cookie chứa refresh token (contracts/auth-admin.md). Record thuần; tầng web chuyển thành
 * header {@code Set-Cookie}.
 */
public final class RefreshCookieSpec {

	public static final String NAME = "admin_refresh";

	/** Trình duyệt chỉ gửi cookie khi gọi {@code /api/admin/auth/*} (refresh, logout). */
	public static final String PATH = "/api/admin/auth";

	public static final String SAME_SITE = "Strict";

	/** @param maxAgeSeconds null = cookie phiên (đóng trình duyệt là mất); 0 = xoá cookie */
	public record CookieSpec(String name, String value, boolean httpOnly, boolean secure, String sameSite, String path,
			Long maxAgeSeconds) {
	}

	private RefreshCookieSpec() {
	}

	public static CookieSpec issue(String token, boolean secure) {
		if (token == null || token.isBlank()) {
			throw new IllegalArgumentException("Refresh token rỗng");
		}
		return new CookieSpec(NAME, token, true, secure, SAME_SITE, PATH, null);
	}

	public static CookieSpec clear(boolean secure) {
		return new CookieSpec(NAME, "", true, secure, SAME_SITE, PATH, 0L);
	}

}
