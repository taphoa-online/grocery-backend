package com.grocery.product.image.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Đọc số và so byte trong tệp ảnh. Nơi gọi tự kiểm biên trước khi đọc số. */
final class Bytes {

	private Bytes() {
	}

	/** {@code prefix} là chuỗi Latin-1; vượt cuối mảng thì là không khớp. */
	static boolean startsWith(byte[] b, int offset, String prefix) {
		byte[] p = prefix.getBytes(StandardCharsets.ISO_8859_1);
		return b.length - offset >= p.length && Arrays.equals(b, offset, offset + p.length, p, 0, p.length);
	}

	static String ascii(byte[] b, int offset, int length) {
		return new String(b, offset, length, StandardCharsets.ISO_8859_1);
	}

	static int u8(byte[] b, int offset) {
		return b[offset] & 0xFF;
	}

	static int u16(byte[] b, int offset, boolean bigEndian) {
		int first = u8(b, offset);
		int second = u8(b, offset + 1);
		return bigEndian ? first << 8 | second : second << 8 | first;
	}

	/** Số 32 bit không dấu, nên trả {@code long}. */
	static long u32(byte[] b, int offset, boolean bigEndian) {
		long first = u16(b, offset, bigEndian);
		long second = u16(b, offset + 2, bigEndian);
		return bigEndian ? first << 16 | second : second << 16 | first;
	}

	static byte[] int32(int value, boolean bigEndian) {
		int v = bigEndian ? value : Integer.reverseBytes(value);
		return new byte[] { (byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v };
	}

}
