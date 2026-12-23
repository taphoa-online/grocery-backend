package com.grocery.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * P6 — Kiểm thời gian của access token (research R6). Tách "hết hạn" (CMS gia hạn rồi gửi lại) khỏi
 * "không hợp lệ" (thiếu mốc thời gian, cấp từ tương lai, hạn dài bất thường → coi như giả mạo).
 */
public final class TokenTime {

	public enum TokenTimeResult {
		VALID, EXPIRED, INVALID
	}

	private TokenTime() {
	}

	/**
	 * @param maxTtl thời gian sống tối đa hợp lệ ({@code exp - iat}); thẻ dài hơn là do ai đó tự ký
	 */
	public static TokenTimeResult check(Instant iat, Instant exp, Instant now, Duration maxTtl) {
		if (iat == null || exp == null || !exp.isAfter(iat)) {
			return TokenTimeResult.INVALID;
		}
		if (Duration.between(iat, exp).compareTo(maxTtl) > 0) {
			return TokenTimeResult.INVALID;
		}
		if (iat.isAfter(now)) {
			return TokenTimeResult.INVALID;
		}
		return now.isBefore(exp) ? TokenTimeResult.VALID : TokenTimeResult.EXPIRED;
	}

}
