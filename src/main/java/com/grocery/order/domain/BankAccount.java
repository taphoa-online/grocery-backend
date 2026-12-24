package com.grocery.order.domain;

import com.grocery.common.text.Texts;

import java.util.Optional;

/**
 * Tài khoản nhận chuyển khoản của cửa hàng.
 *
 * @param bin mã ngân hàng 6 số dùng trong VietQR
 */
public record BankAccount(String bin, String bankName, String number, String holder) {

	/** Rỗng nếu thiếu hoặc sai định dạng bất kỳ trường nào: thà không hiện chuyển khoản còn hơn hiện sai tài khoản. */
	public static Optional<BankAccount> of(String bin, String bankName, String number, String holder) {
		String cleanBin = Texts.normalizeToNull(bin);
		String cleanName = Texts.normalizeToNull(bankName);
		String cleanNumber = Texts.normalizeToNull(number);
		String cleanHolder = Texts.normalizeToNull(holder);
		if (cleanBin == null || cleanName == null || cleanNumber == null || cleanHolder == null
				|| !cleanBin.matches("[0-9]{6}") || !cleanNumber.matches("[0-9A-Za-z]{1,19}")) {
			return Optional.empty();
		}
		return Optional.of(new BankAccount(cleanBin, cleanName, cleanNumber, cleanHolder));
	}

}
