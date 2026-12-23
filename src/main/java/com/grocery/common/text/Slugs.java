package com.grocery.common.text;

import java.util.Set;
import java.util.regex.Pattern;

/** Sinh đường dẫn thân thiện và chọn slug còn trống — dùng chung cho danh mục, sản phẩm. */
public final class Slugs {

	/** Độ dài tối đa của slug lưu trong DB. */
	public static final int MAX_LENGTH = 120;

	/** Độ dài tối đa của phần gốc, chừa chỗ cho hậu tố {@code -2}, {@code -3}… */
	public static final int BASE_MAX_LENGTH = 110;

	private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

	private static final Pattern EDGE_DASHES = Pattern.compile("^-+|-+$");

	private Slugs() {
	}

	/**
	 * "Đồ uống" → {@code do-uong}. Kết quả luôn khớp {@code ^[a-z0-9]+(-[a-z0-9]+)*$}.
	 *
	 * @param fallback dùng khi tên không còn ký tự chữ/số nào (vd. chỉ có emoji)
	 */
	public static String slugify(String name, String fallback) {
		if (name == null) {
			return fallback;
		}
		String s = NON_ALNUM.matcher(Texts.fold(name)).replaceAll("-");
		s = EDGE_DASHES.matcher(s).replaceAll("");
		if (s.length() > BASE_MAX_LENGTH) {
			s = EDGE_DASHES.matcher(s.substring(0, BASE_MAX_LENGTH)).replaceAll("");
		}
		return s.isEmpty() ? fallback : s;
	}

	/** {@code base} nếu chưa dùng; nếu không thì {@code base-N} với N nhỏ nhất (từ 2) còn trống. */
	public static String allocate(String base, Set<String> taken) {
		if (taken == null || !taken.contains(base)) {
			return base;
		}
		for (int n = 2;; n++) {
			String candidate = base + "-" + n;
			if (!taken.contains(candidate)) {
				return candidate;
			}
		}
	}

}
