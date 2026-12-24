package com.grocery.common.text;

import java.util.regex.Pattern;

/** Số di động Việt Nam, lưu dạng {@code 0xxxxxxxxx}. */
public final class Phones {

	/** Áp lên số đã qua {@link #normalize}. */
	public static final String PATTERN = "0[35789][0-9]{8}";

	private static final Pattern SEPARATORS = Pattern.compile("[\\s\\p{Z}.()-]+");

	private static final Pattern WITH_COUNTRY_CODE = Pattern.compile("\\+?84(?:0)?([0-9]{9})");

	private Phones() {
	}

	/**
	 * Bỏ khoảng trắng, dấu chấm, gạch, ngoặc và đổi {@code +84} / {@code 84} thành {@code 0}. Không báo lỗi: số sai được
	 * trả nguyên phần còn lại để bước kiểm theo {@link #PATTERN} từ chối. Trống → {@code null}.
	 */
	public static String normalize(String raw) {
		if (raw == null) {
			return null;
		}
		String compact = SEPARATORS.matcher(raw).replaceAll("");
		if (compact.isEmpty()) {
			return null;
		}
		var matcher = WITH_COUNTRY_CODE.matcher(compact);
		return matcher.matches() ? "0" + matcher.group(1) : compact;
	}

	/** Dạng che để ghi log: {@code 0901234567} → {@code 090****567}. */
	public static String mask(String phone) {
		if (phone == null || !phone.matches(PATTERN)) {
			return "***";
		}
		return phone.substring(0, 3) + "****" + phone.substring(7);
	}

}
