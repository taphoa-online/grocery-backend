package com.grocery.auth.domain;

import java.util.Locale;

/**
 * P1, P2 — Chuẩn hoá và che email. Độ dài tối đa ({@link #MAX_LENGTH}) do validate kiểm; hàm không cắt chuỗi.
 */
public final class Emails {

	/** Giới hạn cột {@code admin_account.email} (data-model.md §1). */
	public static final int MAX_LENGTH = 254;

	private static final String HIDDEN = "***";

	private Emails() {
	}

	/**
	 * P1 — Bỏ khoảng trắng hai đầu (kể cả NBSP, tab, xuống dòng) rồi chuyển chữ thường không phụ thuộc
	 * locale máy. Khoảng trắng ở giữa giữ nguyên để validate báo sai định dạng. {@code null} → {@code null}.
	 */
	public static String normalize(String raw) {
		if (raw == null) {
			return null;
		}
		int start = 0;
		int end = raw.length();
		while (start < end && isSpace(raw.charAt(start))) {
			start++;
		}
		while (end > start && isSpace(raw.charAt(end - 1))) {
			end--;
		}
		return raw.substring(start, end).toLowerCase(Locale.ROOT);
	}

	/**
	 * P2 — Che email để ghi log: giữ ký tự đầu và tên miền ({@code admin@taphoa.vn} → {@code a***@taphoa.vn}).
	 * Không có {@code @} / rỗng / null → {@code ***}.
	 */
	public static String mask(String email) {
		if (email == null || email.isEmpty()) {
			return HIDDEN;
		}
		int at = email.lastIndexOf('@');
		if (at < 0) {
			return HIDDEN;
		}
		String domain = email.substring(at);
		return switch (at) {
			case 0 -> HIDDEN + domain;
			case 1 -> "*" + domain;
			default -> email.charAt(0) + HIDDEN + domain;
		};
	}

	private static boolean isSpace(char c) {
		return Character.isWhitespace(c) || Character.isSpaceChar(c);
	}

}
