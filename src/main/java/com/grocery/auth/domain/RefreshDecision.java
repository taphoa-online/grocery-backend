package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;
import com.grocery.auth.domain.SessionPolicy.SessionPolicyConfig;

import java.time.Duration;
import java.time.Instant;

/**
 * P5 (phần 2) — Quyết định khi gia hạn bằng refresh token (data-model.md §6). Thứ tự kiểm là thứ tự ưu tiên:
 * <ol>
 * <li>không thấy thẻ / phiên bị thu hồi / tài khoản không ACTIVE → {@code AUTH_REQUIRED};</li>
 * <li>phiên quá hạn tuyệt đối hoặc quá lâu không gia hạn → {@code AUTH_SESSION_EXPIRED};</li>
 * <li>thẻ đã xoay: trong thời gian chờ → thử lại; quá thời gian chờ → thu hồi cả phiên (dùng lại thẻ);</li>
 * <li>còn lại → xoay thẻ.</li>
 * </ol>
 */
public final class RefreshDecision {

	/**
	 * Dữ liệu của thẻ đang xét và phiên của nó (data-model.md §2, §3).
	 *
	 * @param tokenRotatedAt          {@code admin_refresh_token.rotated_at}; null = thẻ hiện hành
	 * @param sessionLastRefreshedAt  {@code admin_auth_session.last_refreshed_at}
	 * @param sessionExpiresAt        {@code admin_auth_session.expires_at}
	 * @param sessionRevokedAt        {@code admin_auth_session.revoked_at}; null = còn hiệu lực
	 * @param accountStatus           trạng thái tài khoản chủ phiên
	 */
	public record RefreshInput(Instant tokenRotatedAt, Instant sessionLastRefreshedAt, Instant sessionExpiresAt,
			Instant sessionRevokedAt, AccountStatus accountStatus) {
	}

	public sealed interface Decision permits Rotate, Retry, RevokeForReuse, Reject {
	}

	/** Đánh dấu thẻ cũ đã xoay, phát thẻ mới + access token mới. */
	public record Rotate() implements Decision {
	}

	/** Hai tab cùng gia hạn: trả {@code AUTH_REFRESH_RETRY}, không thu hồi. */
	public record Retry() implements Decision {
	}

	/** Thẻ cũ bị dùng lại sau thời gian chờ: thu hồi cả phiên ({@code REUSE_DETECTED}). */
	public record RevokeForReuse() implements Decision {
	}

	public record Reject(AuthErrorCode code) implements Decision {
	}

	private RefreshDecision() {
	}

	/** @param input null khi không tìm thấy thẻ theo băm */
	public static Decision decide(RefreshInput input, Instant now, SessionPolicyConfig config) {
		if (input == null || input.sessionRevokedAt() != null || input.accountStatus() != AccountStatus.ACTIVE) {
			return new Reject(AuthErrorCode.AUTH_REQUIRED);
		}
		boolean pastAbsolute = !now.isBefore(input.sessionExpiresAt());
		boolean idle = Duration.between(input.sessionLastRefreshedAt(), now).compareTo(config.idleTimeout()) >= 0;
		if (pastAbsolute || idle) {
			return new Reject(AuthErrorCode.AUTH_SESSION_EXPIRED);
		}
		if (input.tokenRotatedAt() != null) {
			Duration sinceRotation = Duration.between(input.tokenRotatedAt(), now);
			return sinceRotation.compareTo(config.reuseGrace()) < 0 ? new Retry() : new RevokeForReuse();
		}
		return new Rotate();
	}

}
