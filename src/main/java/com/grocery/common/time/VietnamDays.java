package com.grocery.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Đổi ngày theo giờ Việt Nam (người dùng chọn trên màn hình) thành khoảng thời gian UTC để lọc trong database. */
public final class VietnamDays {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private VietnamDays() {
	}

	/**
	 * @param start từ thời điểm này, {@code null} = không giới hạn
	 * @param end   tới trước thời điểm này (không gồm), {@code null} = không giới hạn
	 */
	public record Range(Instant start, Instant end) {
	}

	/** Gồm trọn cả ngày {@code from} lẫn ngày {@code to}; {@code from} sau {@code to} cho khoảng rỗng, không phải lỗi. */
	public static Range range(LocalDate from, LocalDate to) {
		return new Range(from == null ? null : startOf(from), to == null ? null : startOf(to.plusDays(1)));
	}

	private static Instant startOf(LocalDate day) {
		return day.atStartOfDay(ZONE).toInstant();
	}

}
