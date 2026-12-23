package com.grocery.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * P5 (phần 1) — Thời hạn phiên đăng nhập (spec FR-014, research R2).
 */
public final class SessionPolicy {

	/**
	 * @param idleTimeout     không gia hạn quá lâu thì hết phiên (30 phút)
	 * @param absoluteTimeout hạn tuyệt đối kể từ lúc đăng nhập (12 giờ)
	 * @param reuseGrace      thẻ vừa xoay bị gửi lại trong khoảng này → yêu cầu thử lại, không coi là đánh cắp
	 */
	public record SessionPolicyConfig(Duration idleTimeout, Duration absoluteTimeout, Duration reuseGrace) {

		public SessionPolicyConfig {
			requirePositive(idleTimeout, "idleTimeout");
			requirePositive(absoluteTimeout, "absoluteTimeout");
			if (reuseGrace == null || reuseGrace.isNegative()) {
				throw new IllegalArgumentException("reuseGrace phải ≥ 0");
			}
		}

		private static void requirePositive(Duration d, String name) {
			if (d == null || d.isNegative() || d.isZero()) {
				throw new IllegalArgumentException(name + " phải > 0");
			}
		}

	}

	/** Mốc thời gian của phiên mới — ánh xạ cột {@code admin_auth_session} (data-model.md §2). */
	public record SessionTimes(Instant createdAt, Instant lastRefreshedAt, Instant expiresAt) {
	}

	private SessionPolicy() {
	}

	public static SessionTimes start(Instant now, SessionPolicyConfig config) {
		return new SessionTimes(now, now, now.plus(config.absoluteTimeout()));
	}

}
