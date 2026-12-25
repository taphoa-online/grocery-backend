package com.grocery.common.time;

import com.grocery.common.time.VietnamDays.Range;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class VietnamDaysTest {

	private static final LocalDate DAY = LocalDate.of(2026, 12, 31);

	@Test
	void oneDayInVietnamStartsAtFivePmUtcTheDayBefore() {
		assertThat(VietnamDays.range(DAY, DAY))
			.isEqualTo(new Range(Instant.parse("2026-12-30T17:00:00Z"), Instant.parse("2026-12-31T17:00:00Z")));
	}

	@Test
	void coversLastSecondOfTheDayButNotMidnight() {
		Range day = VietnamDays.range(DAY, DAY);

		assertThat(Instant.parse("2026-12-31T16:59:59Z")).as("23:59:59 giờ Việt Nam").isBefore(day.end());
		assertThat(Instant.parse("2026-12-31T17:00:00Z")).as("0 giờ hôm sau").isEqualTo(day.end());
	}

	@Test
	void eitherSideCanBeOpen() {
		assertThat(VietnamDays.range(DAY, null)).isEqualTo(new Range(Instant.parse("2026-12-30T17:00:00Z"), VietnamDays.MAX));
		assertThat(VietnamDays.range(null, DAY)).isEqualTo(new Range(VietnamDays.MIN, Instant.parse("2026-12-31T17:00:00Z")));
		assertThat(VietnamDays.range(null, null)).isEqualTo(new Range(VietnamDays.MIN, VietnamDays.MAX));
	}

	@Test
	void absurdDaysAreClamped() {
		assertThat(VietnamDays.range(LocalDate.MIN, LocalDate.MAX))
			.isEqualTo(new Range(VietnamDays.MIN, VietnamDays.MAX));
		assertThat(VietnamDays.range(LocalDate.MAX, LocalDate.MIN))
			.isEqualTo(new Range(VietnamDays.MAX, VietnamDays.MIN));
		assertThat(VietnamDays.range(LocalDate.of(1970, 1, 1), LocalDate.of(9998, 12, 31)))
			.isEqualTo(new Range(VietnamDays.MIN, Instant.parse("9998-12-31T17:00:00Z")));
	}

	@Test
	void reversedDaysGiveEmptyRange() {
		Range range = VietnamDays.range(DAY, DAY.minusDays(1));

		assertThat(range.end()).isBeforeOrEqualTo(range.start());
	}

}
