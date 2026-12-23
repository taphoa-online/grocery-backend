package com.grocery.auth.domain;

import com.grocery.auth.domain.CleanupPolicy.Cutoffs;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CleanupPolicyTest {

	private static final Instant NOW = Instant.parse("2026-12-23T08:00:00Z");

	private static final Duration IDLE = Duration.ofMinutes(30);

	private static final Duration RETENTION = Duration.ofDays(7);

	@Test
	void cutoffsAreRetentionBeforeNow() {
		Cutoffs c = CleanupPolicy.cutoffs(NOW, IDLE, RETENTION);

		assertThat(c.endedBefore()).isEqualTo(Instant.parse("2026-12-16T08:00:00Z"));
		// Phiên bỏ dở kết thúc lúc last_refreshed_at + 30 phút → mốc lùi thêm 30 phút.
		assertThat(c.lastRefreshedBefore()).isEqualTo(Instant.parse("2026-12-16T07:30:00Z"));
		assertThat(c.now()).isEqualTo(NOW);
	}

	@Test
	void shortRetentionStillWorks() {
		Cutoffs c = CleanupPolicy.cutoffs(NOW, Duration.ZERO, Duration.ofSeconds(1));

		assertThat(c.endedBefore()).isEqualTo(NOW.minusSeconds(1));
		assertThat(c.lastRefreshedBefore()).isEqualTo(NOW.minusSeconds(1));
	}

	@Test
	void invalidInputsAreRejected() {
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(null, IDLE, RETENTION))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(NOW, null, RETENTION))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(NOW, IDLE, Duration.ZERO))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(NOW, IDLE, Duration.ofDays(-1)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(NOW, Duration.ofMinutes(-1), RETENTION))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> CleanupPolicy.cutoffs(NOW, IDLE, null))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
