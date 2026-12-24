package com.grocery.cart.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

class CartExpiryTest {

	private static final Instant NOW = Instant.parse("2026-12-24T08:00:00Z");

	@Test
	void lastsThirtyDaysFromLastChange() {
		assertThat(CartExpiry.next(NOW)).isEqualTo(Instant.parse("2027-01-23T08:00:00Z"));
	}

	@Test
	void expiresExactlyAtTheDeadline() {
		Instant expiresAt = CartExpiry.next(NOW);

		assertThat(CartExpiry.isActive(expiresAt, NOW)).isTrue();
		assertThat(CartExpiry.isActive(expiresAt, expiresAt.minus(1, ChronoUnit.MICROS))).isTrue();
		assertThat(CartExpiry.isActive(expiresAt, expiresAt)).isFalse();
		assertThat(CartExpiry.isActive(expiresAt, expiresAt.plusSeconds(1))).isFalse();
	}

}
