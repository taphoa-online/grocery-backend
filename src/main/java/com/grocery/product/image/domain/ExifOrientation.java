package com.grocery.product.image.domain;

/** Đọc và ghi riêng trường hướng xoay của EXIF. */
final class ExifOrientation {

	/** Không xoay; cũng là giá trị dùng khi không đọc được. */
	static final int NORMAL = 1;

	private static final int MAX = 8;

	/** JPEG luôn có phần đầu này, một số tệp WebP / PNG cũng có. Byte thứ 6 là byte đệm, có máy ghi khác 0. */
	private static final String PREFIX = "Exif\0";

	private static final int PREFIX_LENGTH = 6;

	private static final int TAG = 0x0112;

	private static final int TYPE_SHORT = 3;

	private static final int ENTRY_LENGTH = 12;

	private ExifOrientation() {
	}

	/**
	 * Hướng 1–8; {@link #NORMAL} khi không có hoặc EXIF hỏng.
	 * <p>
	 * Bắt buộc mục lục phải trọn vẹn (gồm cả 4 byte trỏ tới mục lục kế) để EXIF do {@link #write} tạo ra không bao giờ
	 * dài hơn EXIF cũ.
	 */
	static int read(byte[] exif) {
		if (exif == null) {
			return NORMAL;
		}
		int start = Bytes.startsWith(exif, 0, PREFIX) ? PREFIX_LENGTH : 0;
		boolean bigEndian = Bytes.startsWith(exif, start, "MM\0*");
		if (!bigEndian && !Bytes.startsWith(exif, start, "II*\0") || exif.length - start < 8) {
			return NORMAL;
		}
		long directory = start + Bytes.u32(exif, start + 4, bigEndian);
		if (directory < start + 8 || directory + 2 > exif.length) {
			return NORMAL;
		}
		int first = (int) directory + 2;
		int count = Bytes.u16(exif, (int) directory, bigEndian);
		if ((long) first + (long) count * ENTRY_LENGTH + 4 > exif.length) {
			return NORMAL;
		}
		for (int i = 0; i < count; i++) {
			int entry = first + i * ENTRY_LENGTH;
			if (Bytes.u16(exif, entry, bigEndian) == TAG) {
				boolean valid = Bytes.u16(exif, entry + 2, bigEndian) == TYPE_SHORT
						&& Bytes.u32(exif, entry + 4, bigEndian) == 1;
				int value = Bytes.u16(exif, entry + 8, bigEndian);
				return valid && value >= NORMAL && value <= MAX ? value : NORMAL;
			}
		}
		return NORMAL;
	}

	/** EXIF (không có phần đầu {@code Exif}) chỉ chứa hướng xoay; mảng rỗng khi không cần ghi (ngoài 2–8). */
	static byte[] write(int orientation) {
		if (orientation <= NORMAL || orientation > MAX) {
			return new byte[0];
		}
		return new byte[] { 'M', 'M', 0, 42, 0, 0, 0, 8, // phần đầu, mục lục ở byte thứ 8
				0, 1, // một trường
				0x01, 0x12, 0, TYPE_SHORT, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, //
				0, 0, 0, 0 }; // không còn mục lục nào nữa
	}

}
