package com.grocery.auth.domain;

import com.grocery.auth.domain.LoginThrottle.Allowed;
import com.grocery.auth.domain.LoginThrottle.Locked;
import com.grocery.auth.domain.LoginThrottle.ThrottlePolicy;
import com.grocery.auth.domain.LoginThrottle.ThrottleState;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginThrottleTest {

	static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

	static final ThrottlePolicy POLICY = new ThrottlePolicy(5, Duration.ofMinutes(15));

	@Nested
	class Check {

		@Test
		void noStateIsAllowed() {
			assertThat(LoginThrottle.check(null, NOW)).isInstanceOf(Allowed.class);
		}

		@Test
		void failuresWithoutLockAreAllowed() {
			assertThat(LoginThrottle.check(new ThrottleState(4, null), NOW)).isInstanceOf(Allowed.class);
		}

		@Test
		void lockInFutureIsLocked() {
			Instant until = NOW.plusSeconds(60);
			assertThat(LoginThrottle.check(new ThrottleState(0, until), NOW)).isEqualTo(new Locked(until));
		}

		@Test
		void lockEndingExactlyNowIsAllowed() {
			assertThat(LoginThrottle.check(new ThrottleState(0, NOW), NOW)).isInstanceOf(Allowed.class);
		}

		@Test
		void lockInPastIsAllowed() {
			assertThat(LoginThrottle.check(new ThrottleState(0, NOW.minusSeconds(1)), NOW)).isInstanceOf(Allowed.class);
		}

	}

	@Nested
	class OnFailure {

		@Test
		void firstFailure() {
			assertThat(LoginThrottle.onFailure(null, NOW, POLICY)).isEqualTo(new ThrottleState(1, null));
		}

		@Test
		void countsUp() {
			assertThat(LoginThrottle.onFailure(new ThrottleState(3, null), NOW, POLICY))
				.isEqualTo(new ThrottleState(4, null));
		}

		@Test
		void reachingMaxLocksAndResetsCount() {
			assertThat(LoginThrottle.onFailure(new ThrottleState(4, null), NOW, POLICY))
				.isEqualTo(new ThrottleState(0, NOW.plus(Duration.ofMinutes(15))));
		}

		@Test
		void expiredLockStartsOver() {
			assertThat(LoginThrottle.onFailure(new ThrottleState(0, NOW.minusSeconds(1)), NOW, POLICY))
				.isEqualTo(new ThrottleState(1, null));
			assertThat(LoginThrottle.onFailure(new ThrottleState(0, NOW), NOW, POLICY))
				.isEqualTo(new ThrottleState(1, null));
		}

		@Test
		void maxOneLocksImmediately() {
			ThrottlePolicy strict = new ThrottlePolicy(1, Duration.ofMinutes(1));
			assertThat(LoginThrottle.onFailure(null, NOW, strict)).isEqualTo(new ThrottleState(0, NOW.plusSeconds(60)));
		}

		@Test
		void failureWhileLockedIsAProgrammingError() {
			assertThatThrownBy(
					() -> LoginThrottle.onFailure(new ThrottleState(0, NOW.plusSeconds(1)), NOW, POLICY))
				.isInstanceOf(IllegalStateException.class);
		}

		@Test
		void invalidPolicyIsRejected() {
			assertThatThrownBy(() -> new ThrottlePolicy(0, Duration.ofMinutes(1)))
				.isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new ThrottlePolicy(5, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new ThrottlePolicy(5, null)).isInstanceOf(IllegalArgumentException.class);
		}

	}

	@Nested
	class RetryAfterSeconds {

		@Test
		void wholeSeconds() {
			assertThat(LoginThrottle.retryAfterSeconds(NOW.plusSeconds(90), NOW)).isEqualTo(90);
		}

		@Test
		void roundsUpFraction() {
			assertThat(LoginThrottle.retryAfterSeconds(NOW.plusMillis(200), NOW)).isEqualTo(1);
			assertThat(LoginThrottle.retryAfterSeconds(NOW.plusMillis(90_001), NOW)).isEqualTo(91);
		}

		@Test
		void pastOrNowOrNullIsZero() {
			assertThat(LoginThrottle.retryAfterSeconds(NOW, NOW)).isZero();
			assertThat(LoginThrottle.retryAfterSeconds(NOW.minusSeconds(5), NOW)).isZero();
			assertThat(LoginThrottle.retryAfterSeconds(null, NOW)).isZero();
		}

	}

}
