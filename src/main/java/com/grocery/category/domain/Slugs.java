package com.grocery.category.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Sinh đường dẫn thân thiện (P3) và chọn slug còn trống (P4) — research.md R4. */
public final class Slugs {

	/** Độ dài tối đa của slug lưu trong DB (data-model §1). */
	public static final int MAX_LENGTH = 120;

	/** Độ dài tối đa của phần gốc, chừa chỗ cho hậu tố {@code -2}, {@code -3}… */
	public static final int BASE_MAX_LENGTH = 110;

	/** Dùng khi tên không còn ký tự chữ/số nào (vd. chỉ có emoji). */
	public static final String FALLBACK = "danh-muc";

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

	private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

	private static final Pattern EDGE_DASHES = Pattern.compile("^-+|-+$");

	private Slugs() {
	}

	/** "Đồ uống" → {@code do-uong}. Kết quả luôn khớp {@code ^[a-z0-9]+(-[a-z0-9]+)*$}. */
	public static String slugify(String name) {
		if (name == null) {
			return FALLBACK;
		}
		String s = name.replace('đ', 'd').replace('Đ', 'D');
		s = Normalizer.normalize(s, Normalizer.Form.NFD);
		s = COMBINING_MARKS.matcher(s).replaceAll("");
		s = s.toLowerCase(Locale.ROOT);
		s = NON_ALNUM.matcher(s).replaceAll("-");
		s = EDGE_DASHES.matcher(s).replaceAll("");
		if (s.length() > BASE_MAX_LENGTH) {
			s = EDGE_DASHES.matcher(s.substring(0, BASE_MAX_LENGTH)).replaceAll("");
		}
		return s.isEmpty() ? FALLBACK : s;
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
