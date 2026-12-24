package com.grocery.order.domain;

import java.nio.charset.StandardCharsets;

/**
 * Chuỗi VietQR chuyển khoản tới tài khoản, theo chuẩn EMVCo: mỗi trường là {@code <mã 2 số><độ dài 2 số><giá trị>}, cuối
 * chuỗi là CRC-16. Storefront vẽ chuỗi này thành hình QR; app ngân hàng điền sẵn tài khoản, số tiền, nội dung.
 */
public final class VietQr {

	private static final String NAPAS = "A000000727";

	private static final String TRANSFER_TO_ACCOUNT = "QRIBFTTA";

	private static final String VND = "704";

	private VietQr() {
	}

	/** @param content chỉ chữ và số không dấu; app ngân hàng có thể bỏ ký tự khác */
	public static String payload(BankAccount bank, long amount, String content) {
		String beneficiary = field("00", bank.bin()) + field("01", bank.number());
		String merchant = field("00", NAPAS) + field("01", beneficiary) + field("02", TRANSFER_TO_ACCOUNT);
		// 01 = 12: mã dùng một lần, có sẵn số tiền.
		String body = field("00", "01") + field("01", "12") + field("38", merchant) + field("53", VND)
				+ field("54", Long.toString(amount)) + field("58", "VN") + field("62", field("08", content)) + "6304";
		return body + crc16(body);
	}

	private static String field(String id, String value) {
		if (value.isEmpty() || value.length() > 99) {
			throw new IllegalArgumentException("Trường " + id + " của VietQR phải dài 1–99 ký tự");
		}
		return "%s%02d%s".formatted(id, value.length(), value);
	}

	/** CRC-16/CCITT-FALSE: đa thức 0x1021, khởi đầu 0xFFFF. */
	private static String crc16(String text) {
		int crc = 0xFFFF;
		for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
			crc ^= (b & 0xFF) << 8;
			for (int i = 0; i < 8; i++) {
				crc = ((crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1) & 0xFFFF;
			}
		}
		return "%04X".formatted(crc);
	}

}
