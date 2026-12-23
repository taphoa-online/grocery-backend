package com.grocery.auth.domain;

import java.util.Base64;
import java.util.Optional;

/**
 * P10 — Khoá ký JWT ({@code JWT_SECRET}): base64 của ≥ 32 byte (256 bit, tối thiểu cho HS256 — research R7).
 * Thông báo lỗi không bao giờ chứa giá trị khoá.
 */
public final class JwtSecretPolicy {

	public static final int MIN_BYTES = 32;

	public enum Violation {
		MISSING, NOT_BASE64, TOO_SHORT
	}

	private JwtSecretPolicy() {
	}

	public static Optional<Violation> check(String base64) {
		if (base64 == null || base64.isBlank()) {
			return Optional.of(Violation.MISSING);
		}
		byte[] bytes;
		try {
			bytes = Base64.getDecoder().decode(base64.strip());
		}
		catch (IllegalArgumentException notBase64) {
			return Optional.of(Violation.NOT_BASE64);
		}
		return bytes.length < MIN_BYTES ? Optional.of(Violation.TOO_SHORT) : Optional.empty();
	}

	/** Giải mã khoá đã hợp lệ; không hợp lệ → {@link IllegalArgumentException} nêu lý do (không nêu giá trị). */
	public static byte[] keyBytes(String base64) {
		Optional<Violation> violation = check(base64);
		if (violation.isPresent()) {
			throw new IllegalArgumentException("JWT_SECRET không hợp lệ: " + violation.get());
		}
		return Base64.getDecoder().decode(base64.strip());
	}

}
