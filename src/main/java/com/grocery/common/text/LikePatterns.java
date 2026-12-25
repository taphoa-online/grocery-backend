package com.grocery.common.text;

import java.util.regex.Pattern;

/** Mẫu {@code LIKE} cho ô tìm kiếm trên các cột {@code search_text} (chữ thường, bỏ dấu). */
public final class LikePatterns {

	/** Mệnh đề đi kèm mọi {@code LIKE} dùng {@link #contains}. */
	public static final String ESCAPE_CLAUSE = " escape '\\'";

	/** PostgreSQL không nhận ký tự {@code \0}: không bỏ đi thì {@code ?q=%00} thành lỗi 500. */
	private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

	private LikePatterns() {
	}

	/** Chứa từ khoá; {@code %}, {@code _}, {@code \} là ký tự thường. Trống → {@code null} (không lọc). */
	public static String contains(String keyword) {
		String text = keyword == null ? null : CONTROL.matcher(keyword).replaceAll(" ");
		text = Texts.fold(Texts.normalizeToNull(text));
		if (text == null) {
			return null;
		}
		return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
	}

}
