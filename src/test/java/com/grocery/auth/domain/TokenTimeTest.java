package com.grocery.auth.domain;

import com.grocery.auth.domain.TokenTime.TokenTimeResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TokenTimeTest {

	static final Instant IAT = Instant.parse("2026-12-23T10:00:00Z");

	static final Instant EXP = IAT.plus(Duration.ofMinutes(5));

	static final Duration MAX = Duration.ofMinutes(5);

	@Test
	void validBeforeExpiry() {
		assertThat(TokenTime.check(IAT, EXP, IAT.plus(Duration.ofMinutes(4)).plusSeconds(59), MAX))
			.isEqualTo(TokenTimeResult.VALID);
	}

	@Test
	void validAtIssueInstant() {
		assertThat(TokenTime.check(IAT, EXP, IAT, MAX)).isEqualTo(TokenTimeResult.VALID);
	}

	@Test
	void expiredAtExp() {
		assertThat(TokenTime.check(IAT, EXP, EXP, MAX)).isEqualTo(TokenTimeResult.EXPIRED);
		assertThat(TokenTime.check(IAT, EXP, EXP.plusSeconds(3600), MAX)).isEqualTo(TokenTimeResult.EXPIRED);
	}

	@Test
	void missingTimesAreInvalid() {
		assertThat(TokenTime.check(IAT, null, IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
		assertThat(TokenTime.check(null, EXP, IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
	}

	@Test
	void issuedInFutureIsInvalid() {
		assertThat(TokenTime.check(IAT, EXP, IAT.minusSeconds(1), MAX)).isEqualTo(TokenTimeResult.INVALID);
	}

	@Test
	void lifetimeLongerThanAllowedIsInvalid() {
		assertThat(TokenTime.check(IAT, EXP.plusSeconds(1), IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
		assertThat(TokenTime.check(IAT, IAT.plus(Duration.ofDays(365)), IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
	}

	@Test
	void expNotAfterIatIsInvalid() {
		assertThat(TokenTime.check(IAT, IAT, IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
		assertThat(TokenTime.check(IAT, IAT.minusSeconds(1), IAT, MAX)).isEqualTo(TokenTimeResult.INVALID);
	}

}
