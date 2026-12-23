package com.grocery.product.image;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Nội dung tệp mẫu: chỉ cần đúng các byte đầu, phần sau tuỳ ý. */
final class TestImages {

	static final byte[] JPEG = latin1("\u00FF\u00D8\u00FF\u00E0 anh jpeg");

	static final byte[] PNG = latin1("\u0089PNG\r\n\u001A\n anh png");

	static final byte[] WEBP = latin1("RIFF....WEBP anh webp");

	private TestImages() {
	}

	/** JPEG dài đúng {@code size} byte. */
	static byte[] jpegOf(int size) {
		return Arrays.copyOf(JPEG, size);
	}

	private static byte[] latin1(String s) {
		return s.getBytes(StandardCharsets.ISO_8859_1);
	}

}
