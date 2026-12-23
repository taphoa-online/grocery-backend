package com.grocery.product.domain;

import com.grocery.common.text.Texts;

/** Mã vạch: tuỳ chọn, 8–14 chữ số ASCII. Không kiểm số kiểm tra. */
public final class Barcodes {

	/** Áp lên mã đã {@link #normalize}. */
	public static final String PATTERN = "[0-9]{8,14}";

	private Barcodes() {
	}

	/** Cắt khoảng trắng đầu cuối; rỗng → {@code null} (không có mã vạch). */
	public static String normalize(String raw) {
		String text = Texts.normalize(raw);
		return text == null || text.isEmpty() ? null : text;
	}

}
