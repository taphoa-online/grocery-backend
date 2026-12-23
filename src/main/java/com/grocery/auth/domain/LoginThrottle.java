package com.grocery.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * P4 — Tạm khoá đăng nhập sau nhiều lần sai liên tiếp (spec FR-018, research R9). Trạng thái ánh xạ bảng
 * {@code admin_login_attempt} (data-model.md §4): {@code failed_count}, {@code locked_until}.
 */
public final class LoginThrottle {

	/** Trạng thái bộ đếm của một email; {@code null} nghĩa là chưa sai lần nào. */
	public record ThrottleState(int failedCount, Instant lockedUntil) {
	}

	/** Sai {@code maxFailures} lần liên tiếp → khoá {@code lockDuration}. */
	public record ThrottlePolicy(int maxFailures, Duration lockDuration) {

		public ThrottlePolicy {
			if (maxFailures < 1) {
				throw new IllegalArgumentException("maxFailures phải ≥ 1");
			}
			if (lockDuration == null || lockDuration.isNegative() || lockDuration.isZero()) {
				throw new IllegalArgumentException("lockDuration phải > 0");
			}
		}

	}

	public sealed interface CheckResult permits Allowed, Locked {
	}

	public record Allowed() implements CheckResult {
	}

	public record Locked(Instant until) implements CheckResult {
	}

	private LoginThrottle() {
	}

	/** Đang khoá khi {@code lockedUntil > now}; đúng bằng {@code now} là đã hết khoá. */
	public static CheckResult check(ThrottleState state, Instant now) {
		if (state != null && isLocked(state, now)) {
			return new Locked(state.lockedUntil());
		}
		return new Allowed();
	}

	/**
	 * Ghi nhận thêm một lần sai. Đủ {@code maxFailures} → khoá và đặt bộ đếm về 0. Khoá cũ đã hết → đếm lại
	 * từ 1. Gọi khi đang khoá là lỗi lập trình (đang khoá thì không được so mật khẩu).
	 */
	public static ThrottleState onFailure(ThrottleState state, Instant now, ThrottlePolicy policy) {
		if (state != null && isLocked(state, now)) {
			throw new IllegalStateException("Không ghi lượt sai khi đang tạm khoá");
		}
		int previous = (state == null || state.lockedUntil() != null) ? 0 : state.failedCount();
		int count = previous + 1;
		if (count >= policy.maxFailures()) {
			return new ThrottleState(0, now.plus(policy.lockDuration()));
		}
		return new ThrottleState(count, null);
	}

	/** Số giây (làm tròn lên) tới lúc hết khoá, cho header {@code Retry-After}; đã hết → 0. */
	public static long retryAfterSeconds(Instant lockedUntil, Instant now) {
		if (lockedUntil == null || !lockedUntil.isAfter(now)) {
			return 0;
		}
		Duration left = Duration.between(now, lockedUntil);
		return left.getSeconds() + (left.getNano() > 0 ? 1 : 0);
	}

	private static boolean isLocked(ThrottleState state, Instant now) {
		return state.lockedUntil() != null && state.lockedUntil().isAfter(now);
	}

}
