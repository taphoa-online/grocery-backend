package com.grocery.common.error;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static com.grocery.common.error.ErrorHeaders.RETRY_AFTER_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

class ErrorHeadersTest {

	@Test
	void positiveRetryAfterBecomesHeader() {
		assertThat(ErrorHeaders.from(Map.of(RETRY_AFTER_SECONDS, 900L))).containsExactly(Map.entry("Retry-After", "900"));
		assertThat(ErrorHeaders.from(Map.of(RETRY_AFTER_SECONDS, 1))).containsExactly(Map.entry("Retry-After", "1"));
	}

	@Test
	void otherParamsAreIgnored() {
		assertThat(ErrorHeaders.from(Map.of("retryAt", "2026-12-23T08:00:00Z", RETRY_AFTER_SECONDS, 60L)))
			.containsOnlyKeys("Retry-After");
		assertThat(ErrorHeaders.from(Map.of("ten", "Mì gói"))).isEmpty();
	}

	@Test
	void missingOrEmptyParamsGiveNoHeader() {
		assertThat(ErrorHeaders.from(null)).isEmpty();
		assertThat(ErrorHeaders.from(Map.of())).isEmpty();
		Map<String, Object> withNull = new HashMap<>();
		withNull.put(RETRY_AFTER_SECONDS, null);
		assertThat(ErrorHeaders.from(withNull)).isEmpty();
	}

	@Test
	void zeroNegativeOrNonNumberGiveNoHeader() {
		assertThat(ErrorHeaders.from(Map.of(RETRY_AFTER_SECONDS, 0L))).isEmpty();
		assertThat(ErrorHeaders.from(Map.of(RETRY_AFTER_SECONDS, -5L))).isEmpty();
		assertThat(ErrorHeaders.from(Map.of(RETRY_AFTER_SECONDS, "900"))).isEmpty();
	}

}
