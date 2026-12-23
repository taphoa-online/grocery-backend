package com.grocery.auth.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * P11 — Claim của access token (data-model.md §5). JWT chỉ được ký, không mã hoá: ai cũng đọc được nội dung
 * nên tuyệt đối không có email, tên hay dữ liệu cá nhân.
 */
public final class AccessTokenClaims {

	public static final String ROLE = "role";

	public static final String SESSION_ID = "sid";

	private AccessTokenClaims() {
	}

	/**
	 * {@code iat} làm tròn xuống giây (JWT lưu theo giây) để {@code exp - iat} đúng bằng {@code ttl}.
	 */
	public static Map<String, Object> build(String issuer, long accountId, AdminRole role, UUID sessionId, String jti,
			Instant now, Duration ttl) {
		if (role == null || sessionId == null || now == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
			throw new IllegalArgumentException("Thiếu dữ liệu để dựng access token");
		}
		Instant iat = now.truncatedTo(ChronoUnit.SECONDS);
		Map<String, Object> claims = new LinkedHashMap<>();
		claims.put("iss", issuer);
		claims.put("sub", Long.toString(accountId));
		claims.put(ROLE, role.name());
		claims.put(SESSION_ID, sessionId.toString());
		claims.put("jti", jti);
		claims.put("iat", iat);
		claims.put("exp", iat.plus(ttl));
		return Collections.unmodifiableMap(claims);
	}

}
