package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;
import com.grocery.auth.domain.RefreshDecision.Decision;
import com.grocery.auth.domain.RefreshDecision.Reject;
import com.grocery.auth.domain.RefreshDecision.RefreshInput;
import com.grocery.auth.domain.RefreshDecision.RevokeForReuse;
import com.grocery.auth.domain.RefreshDecision.Retry;
import com.grocery.auth.domain.RefreshDecision.Rotate;
import com.grocery.auth.domain.SessionPolicy.SessionPolicyConfig;
import com.grocery.auth.domain.SessionPolicy.SessionTimes;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefreshDecisionTest {

	static final Instant LOGIN = Instant.parse("2026-12-23T08:00:00Z");

	static final SessionPolicyConfig CFG = new SessionPolicyConfig(Duration.ofMinutes(30), Duration.ofHours(12),
			Duration.ofSeconds(10));

	/** Phiên đăng nhập lúc LOGIN, gia hạn gần nhất lúc {@code lastRefreshed}, thẻ đang xét xoay lúc {@code rotated}. */
	static RefreshInput input(Instant lastRefreshed, Instant rotated, Instant revoked, AccountStatus status) {
		return new RefreshInput(rotated, lastRefreshed, LOGIN.plus(Duration.ofHours(12)), revoked, status);
	}

	static RefreshInput fresh(Instant lastRefreshed) {
		return input(lastRefreshed, null, null, AccountStatus.ACTIVE);
	}

	static Decision decide(RefreshInput in, Instant now) {
		return RefreshDecision.decide(in, now, CFG);
	}

	// ------------------------------------------------------------------ SessionPolicy.start

	@Nested
	class Start {

		@Test
		void expiresAfterAbsoluteTimeout() {
			assertThat(SessionPolicy.start(LOGIN, CFG))
				.isEqualTo(new SessionTimes(LOGIN, LOGIN, LOGIN.plus(Duration.ofHours(12))));
		}

		@Test
		void invalidConfigIsRejected() {
			assertThatThrownBy(() -> new SessionPolicyConfig(Duration.ZERO, Duration.ofHours(1), Duration.ofSeconds(1)))
				.isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new SessionPolicyConfig(Duration.ofMinutes(1), null, Duration.ofSeconds(1)))
				.isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(
					() -> new SessionPolicyConfig(Duration.ofMinutes(1), Duration.ofHours(1), Duration.ofSeconds(-1)))
				.isInstanceOf(IllegalArgumentException.class);
		}

	}

	// ------------------------------------------------------------------ decide: thành công

	@Nested
	class Rotates {

		@Test
		void freshSession() {
			assertThat(decide(fresh(LOGIN), LOGIN.plusSeconds(1))).isInstanceOf(Rotate.class);
		}

		@Test
		void justBeforeIdleTimeout() {
			Instant now = LOGIN.plus(Duration.ofMinutes(29)).plusSeconds(59);
			assertThat(decide(fresh(LOGIN), now)).isInstanceOf(Rotate.class);
		}

		@Test
		void idleIsMeasuredFromLastRefresh() {
			Instant last = LOGIN.plus(Duration.ofHours(5));
			assertThat(decide(fresh(last), last.plus(Duration.ofMinutes(20)))).isInstanceOf(Rotate.class);
		}

	}

	// ------------------------------------------------------------------ decide: từ chối

	@Nested
	class Rejects {

		@Test
		void tokenNotFound() {
			assertThat(decide(null, LOGIN)).isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void revokedSession() {
			assertThat(decide(input(LOGIN, null, LOGIN.plusSeconds(5), AccountStatus.ACTIVE), LOGIN.plusSeconds(10)))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void disabledAccount() {
			assertThat(decide(input(LOGIN, null, null, AccountStatus.DISABLED), LOGIN.plusSeconds(10)))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void missingAccountStatusIsTreatedAsUnusable() {
			assertThat(decide(input(LOGIN, null, null, null), LOGIN.plusSeconds(10)))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void exactlyIdleTimeout() {
			assertThat(decide(fresh(LOGIN), LOGIN.plus(Duration.ofMinutes(30))))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_SESSION_EXPIRED));
		}

		@Test
		void exactlyAbsoluteTimeoutEvenIfRefreshedRecently() {
			Instant expires = LOGIN.plus(Duration.ofHours(12));
			assertThat(decide(fresh(expires.minusSeconds(60)), expires))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_SESSION_EXPIRED));
		}

	}

	// ------------------------------------------------------------------ decide: thẻ đã xoay

	@Nested
	class Reuse {

		@Test
		void withinGraceAsksToRetry() {
			Instant rotated = LOGIN.plusSeconds(100);
			assertThat(decide(input(rotated, rotated, null, AccountStatus.ACTIVE), rotated.plusSeconds(9)))
				.isInstanceOf(Retry.class);
		}

		@Test
		void atGraceRevokes() {
			Instant rotated = LOGIN.plusSeconds(100);
			assertThat(decide(input(rotated, rotated, null, AccountStatus.ACTIVE), rotated.plusSeconds(10)))
				.isInstanceOf(RevokeForReuse.class);
		}

		@Test
		void clockSkewWithRotationInFutureIsRetryNotError() {
			Instant rotated = LOGIN.plusSeconds(100);
			assertThat(decide(input(rotated, rotated, null, AccountStatus.ACTIVE), rotated.minusSeconds(3)))
				.isInstanceOf(Retry.class);
		}

	}

	// ------------------------------------------------------------------ decide: thứ tự ưu tiên

	@Nested
	class Priority {

		@Test
		void revokedBeatsOldRotation() {
			Instant rotated = LOGIN.plusSeconds(100);
			assertThat(decide(input(rotated, rotated, rotated.plusSeconds(1), AccountStatus.ACTIVE),
					rotated.plusSeconds(60)))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void disabledBeatsExpired() {
			assertThat(decide(input(LOGIN, null, null, AccountStatus.DISABLED), LOGIN.plus(Duration.ofHours(13))))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_REQUIRED));
		}

		@Test
		void expiredBeatsOldRotationNoTheftAlarmOnDeadSession() {
			Instant rotated = LOGIN.plusSeconds(100);
			assertThat(decide(input(rotated, rotated, null, AccountStatus.ACTIVE), rotated.plus(Duration.ofHours(1))))
				.isEqualTo(new Reject(AuthErrorCode.AUTH_SESSION_EXPIRED));
		}

	}

}
