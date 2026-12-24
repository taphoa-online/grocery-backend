package com.grocery.order.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VietQrTest {

	private static final BankAccount BANK = new BankAccount("970416", "ACB", "257678859", "NGUYEN VAN A");

	/** Chuỗi mẫu công khai của thư viện vietnam-qr-pay. */
	@Test
	void matchesPublishedSample() {
		assertThat(VietQr.payload(BANK, 999_999, "Cam on nhe"))
			.isEqualTo("00020101021238530010A0000007270123000697041601092576788590208QRIBFTTA"
					+ "530370454069999995802VN62140810Cam on nhe6304E786");
	}

	@Test
	void lengthsHaveTwoDigits() {
		assertThat(VietQr.payload(BANK, 1, "A")).contains("54011", "62050801A");
		assertThat(VietQr.payload(BANK, 4_950_000_020_000L, "DH7K2M9QXW")).as("số tiền lớn nhất, 13 chữ số")
			.contains("54134950000020000")
			.contains("62140810DH7K2M9QXW")
			.matches(".*6304[0-9A-F]{4}");
	}

	@Test
	void emptyContentIsABug() {
		assertThatThrownBy(() -> VietQr.payload(BANK, 1, "")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void bankAccountIsTrimmed() {
		assertThat(BankAccount.of(" 970416 ", "ACB", " 257678859", "NGUYEN VAN A ")).contains(BANK);
	}

	/** Thiếu hoặc sai một trường thì tắt hẳn chuyển khoản, không hiện tài khoản sai. */
	@ParameterizedTest
	@CsvSource(nullValues = "null", value = { "null, ACB, 257678859, NGUYEN VAN A", "970416, '', 257678859, NGUYEN VAN A",
			"970416, ACB, ' ', NGUYEN VAN A", "970416, ACB, 257678859, null", "97041, ACB, 257678859, NGUYEN VAN A",
			"97041a, ACB, 257678859, NGUYEN VAN A", "970416, ACB, 2576 78859, NGUYEN VAN A",
			"970416, ACB, 12345678901234567890, NGUYEN VAN A" })
	void incompleteBankAccountIsIgnored(String bin, String bankName, String number, String holder) {
		assertThat(BankAccount.of(bin, bankName, number, holder)).isEmpty();
	}

}
