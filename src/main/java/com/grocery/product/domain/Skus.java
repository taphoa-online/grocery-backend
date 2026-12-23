package com.grocery.product.domain;

import com.grocery.common.text.Texts;

import java.util.Locale;

/** SKU (mã nội bộ): chuẩn hoá về chữ hoa để so trùng không phân biệt hoa thường, và tự sinh mã. */
public final class Skus {

	public static final int MAX_LENGTH = 50;

	/** Áp lên SKU đã {@link #normalize}. */
	public static final String PATTERN = "[A-Z0-9._-]+";

	private Skus() {
	}

	/** Cắt khoảng trắng đầu cuối, chuyển chữ hoa; rỗng → {@code null} (nghĩa là "để hệ thống tự sinh"). */
	public static String normalize(String raw) {
		String text = Texts.normalize(raw);
		return text == null || text.isEmpty() ? null : text.toUpperCase(Locale.ROOT);
	}

	/** {@code 12} → {@code SP000012}. Quá 6 chữ số thì mã dài ra, không cắt. */
	public static String generate(long number) {
		return String.format(Locale.ROOT, "SP%06d", number);
	}

}
