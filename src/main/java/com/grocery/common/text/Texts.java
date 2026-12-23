package com.grocery.common.text;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chuẩn hoá chữ người dùng nhập, khoá so trùng và dạng bỏ dấu — dùng chung cho danh mục, sản phẩm.
 * <p>
 * Không cắt chuỗi dài: việc báo "quá dài" thuộc về validate.
 */
public final class Texts {

	/** Mọi khoảng trắng Unicode (space, tab, xuống dòng, NBSP…). */
	private static final Pattern WHITESPACE = Pattern.compile("[\\s\\p{Z}]+");

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

	private Texts() {
	}

	/** NFC → cắt khoảng trắng đầu cuối → gộp khoảng trắng liên tiếp thành một dấu cách. */
	public static String normalize(String raw) {
		if (raw == null) {
			return null;
		}
		String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
		return WHITESPACE.matcher(nfc).replaceAll(" ").strip();
	}

	/** Như {@link #normalize} nhưng rỗng → {@code null}; dùng cho trường tuỳ chọn. */
	public static String normalizeToNull(String raw) {
		String text = normalize(raw);
		return text == null || text.isEmpty() ? null : text;
	}

	/** Văn bản nhiều dòng: NFC, cắt khoảng trắng đầu cuối (giữ xuống dòng bên trong); rỗng → {@code null}. */
	public static String normalizeMultiline(String raw) {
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

	/** Bỏ dấu và chuyển chữ thường: "Đường Phèn" → "duong phen". Không đổi khoảng trắng; {@code null} giữ nguyên. */
	public static String fold(String text) {
		if (text == null) {
			return null;
		}
		String decomposed = Normalizer.normalize(text.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFD);
		return COMBINING_MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
	}

}
