package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentDeadlineTest {

	private static final Instant NOW = Instant.parse("2026-12-31T20:00:00Z");

	@Test
	void transferHasTwentyFourHours() {
		assertThat(PaymentDeadline.of(NOW, PaymentMethod.BANK_TRANSFER)).isEqualTo("2027-01-01T20:00:00Z");
		assertThat(PaymentDeadline.of(NOW, PaymentMethod.COD)).isNull();
	}

	@Test
	void overdueExactlyAtTheDeadline() {
		assertThat(PaymentDeadline.isOverdue(NOW, NOW.minus(1, ChronoUnit.MICROS))).isFalse();
		assertThat(PaymentDeadline.isOverdue(NOW, NOW)).isTrue();
		assertThat(PaymentDeadline.isOverdue(NOW, NOW.plusSeconds(1))).isTrue();
		assertThat(PaymentDeadline.isOverdue(null, NOW)).as("COD").isFalse();
	}

}
