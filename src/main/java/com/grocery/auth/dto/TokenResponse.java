package com.grocery.auth.dto;

import com.grocery.auth.domain.AdminMapper.AdminMe;

/**
 * Phản hồi đăng nhập / gia hạn (contracts/auth-admin.md). Refresh token KHÔNG nằm ở đây — chỉ ở cookie.
 *
 * @param expiresIn số giây access token còn sống
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, AdminMe account) {

	public static final String BEARER = "Bearer";

	@Override
	public String toString() {
		return "TokenResponse[accessToken=***, expiresIn=" + expiresIn + "]";
	}

}
