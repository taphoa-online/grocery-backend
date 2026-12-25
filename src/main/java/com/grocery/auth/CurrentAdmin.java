package com.grocery.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** Đọc quản trị viên đang gọi API từ access token đã được kiểm. */
public final class CurrentAdmin {

	private CurrentAdmin() {
	}

	/** Id tài khoản ({@code admin_account.id}). */
	public static long id(Jwt jwt) {
		return Long.parseLong(jwt.getSubject());
	}

}
