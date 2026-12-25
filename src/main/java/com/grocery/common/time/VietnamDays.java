package com.grocery.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Đổi ngày theo giờ Việt Nam (người dùng chọn trên màn hình) thành khoảng thời gian UTC để lọc trong database. */
public final class VietnamDays {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	/** Mốc thay cho đầu để trống. Ngày ngoài khoảng này cũng bị kéo về đây: database không lưu được năm quá lớn. */
	public static final Instant MIN = Instant.EPOCH;

	public static final Instant MAX = Instant.parse("9999-12-31T00:00:00Z");

	private VietnamDays() {
	}

	/**
	 * @param start từ thời điểm này
	 * @param end   tới trước thời điểm này (không gồm)
	 */
	public record Range(Instant start, Instant end) {
	}

	/**
	 * Gồm trọn cả ngày {@code from} lẫn ngày {@code to}; {@code null} = không giới hạn đầu đó; {@code from} sau
	 * {@code to} cho khoảng rỗng, không phải lỗi.
	 */
	public static Range range(LocalDate from, LocalDate to) {
		return new Range(from == null ? MIN : startOf(from, 0), to == null ? MAX : startOf(to, 1));
	}

	private static Instant startOf(LocalDate day, int plusDays) {
		if (day.getYear() < 1970) {
			return MIN;
		}
		if (day.getYear() >= 9999) {
			return MAX;
		}
		Instant start = day.plusDays(plusDays).atStartOfDay(ZONE).toInstant();
		return start.isBefore(MIN) ? MIN : start;
	}

}
