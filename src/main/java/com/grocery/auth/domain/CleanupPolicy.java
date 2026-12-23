package com.grocery.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Mốc thời gian cho job dọn dữ liệu cũ (research R10). Phiên "đã kết thúc" là phiên bị thu hồi, hết hạn tuyệt
 * đối, hoặc bỏ dở quá thời gian không thao tác; xoá khi đã kết thúc hơn {@code retention}. Lượt đăng nhập sai
 * xoá khi lần sai cuối cũ hơn {@code retention} và không còn khoá.
 */
public final class CleanupPolicy {

	/**
	 * @param endedBefore xoá phiên có {@code revoked_at} hoặc {@code expires_at} trước mốc này; xoá lượt sai có
	 * {@code last_failed_at} trước mốc này
	 * @param lastRefreshedBefore xoá phiên bỏ dở có {@code last_refreshed_at} trước mốc này (kết thúc lúc
	 * {@code last_refreshed_at + idle})
	 * @param now lượt sai còn khoá ({@code locked_until > now}) thì giữ lại
	 */
	public record Cutoffs(Instant endedBefore, Instant lastRefreshedBefore, Instant now) {
	}

	private CleanupPolicy() {
	}

	public static Cutoffs cutoffs(Instant now, Duration idleTimeout, Duration retention) {
		if (now == null || idleTimeout == null || retention == null) {
			throw new IllegalArgumentException("now, idleTimeout, retention không được null");
		}
		if (idleTimeout.isNegative()) {
			throw new IllegalArgumentException("idleTimeout không được âm");
		}
		if (retention.isNegative() || retention.isZero()) {
			throw new IllegalArgumentException("retention phải > 0");
		}
		Instant endedBefore = now.minus(retention);
		return new Cutoffs(endedBefore, endedBefore.minus(idleTimeout), now);
	}

}
