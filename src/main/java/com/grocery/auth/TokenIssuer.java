package com.grocery.auth;

import com.grocery.auth.domain.AdminRole;

import java.time.Instant;
import java.util.UUID;

/** Phát thẻ: ký access token JWT và sinh refresh token mờ ngẫu nhiên. */
public interface TokenIssuer {

	String accessToken(long accountId, AdminRole role, UUID sessionId, Instant now);

	/** Thời gian sống của access token (giây) — trường {@code expiresIn}. */
	long accessTtlSeconds();

	/** Refresh token mới (43 ký tự base64url, 256 bit ngẫu nhiên). */
	String newRefreshToken();

}
