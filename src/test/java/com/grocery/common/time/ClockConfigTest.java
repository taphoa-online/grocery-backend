package com.grocery.common.time;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ClockConfigTest {

	private final Clock clock = new ClockConfig().clock();

	@Test
	void isUtc() {
		assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
	}

	/** Linux cho nano giây; PostgreSQL chỉ lưu micro giây → giờ của ứng dụng không được có phần lẻ dưới µs. */
	@Test
	void hasNoSubMicrosecondDigits() {
		for (int i = 0; i < 1_000; i++) {
			Instant now = clock.instant();
			assertThat(now.getNano() % 1_000).as(now.toString()).isZero();
		}
	}

	@Test
	void staysCloseToRealTime() {
		Instant before = Instant.now().minusMillis(1);
		Instant now = clock.instant();
		assertThat(now).isAfter(before).isBeforeOrEqualTo(Instant.now());
	}

}
