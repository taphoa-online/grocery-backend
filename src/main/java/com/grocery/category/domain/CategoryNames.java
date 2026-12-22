package com.grocery.category.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chuẩn hoá tên danh mục (P1) và khoá so trùng (P2) — research.md R3.
 * <p>
 * Không cắt chuỗi dài: việc báo "quá dài" thuộc về validate.
 */
public final class CategoryNames {

	/** Mọi khoảng trắng Unicode (space, tab, xuống dòng, NBSP…). */
	private static final Pattern WHITESPACE = Pattern.compile("[\\s\\p{Z}]+");

	private CategoryNames() {
	}

	/** NFC → cắt khoảng trắng đầu cuối → gộp khoảng trắng liên tiếp thành một dấu cách. */
	public static String normalize(String raw) {
		if (raw == null) {
			return null;
		}
		String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
		return WHITESPACE.matcher(nfc).replaceAll(" ").strip();
	}

	/** Mô tả: NFC, cắt khoảng trắng đầu cuối (giữ xuống dòng bên trong); rỗng → {@code null}. */
	public static String normalizeDescription(String raw) {
		if (raw == null) {
			return null;
		}
		String trimmed = Normalizer.normalize(raw, Normalizer.Form.NFC).replaceAll("^[\\s\\p{Z}]+|[\\s\\p{Z}]+$", "");
		return trimmed.isEmpty() ? null : trimmed;
	}

	/**
	 * Khoá so trùng: tên chuẩn hoá ở chữ thường, không phụ thuộc locale máy chủ. Giữ dấu tiếng Việt ("Đồ
	 * uống" khác "Do uong").
	 */
	public static String key(String name) {
		String normalized = normalize(name);
		return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
	}

}
