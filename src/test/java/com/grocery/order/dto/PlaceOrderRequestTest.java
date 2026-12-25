package com.grocery.order.dto;

import com.grocery.order.domain.PaymentMethod;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class PlaceOrderRequestTest {

	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	private static PlaceOrderRequest request(String name, String phone, String address, String note) {
		return new PlaceOrderRequest("a".repeat(64), "5b0c0f5e-6d0f-4a52-9a53-0f7c1f0f8a11", PaymentMethod.COD, name,
				phone, address, "Phường Bến Thành", "TP. Hồ Chí Minh", note);
	}

	private static Set<String> invalidFields(PlaceOrderRequest r) {
		return VALIDATOR.validate(r).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
	}

	@Test
	void valuesAreNormalized() {
		PlaceOrderRequest r = request("  Nguyễn   Văn A ", "+84 90 123 4567", "12 Lê Lợi\n", "  dòng 1\n\tdòng 2  ");

		assertThat(r.recipientName()).isEqualTo("Nguyễn Văn A");
		assertThat(r.phone()).isEqualTo("0901234567");
		assertThat(r.addressLine()).isEqualTo("12 Lê Lợi");
		assertThat(r.note()).isEqualTo("dòng 1\n\tdòng 2");
		assertThat(invalidFields(r)).isEmpty();
	}

	@Test
	void lengthLimits() {
		assertThat(invalidFields(request("a".repeat(100), "0901234567", "b".repeat(200), "c".repeat(500)))).isEmpty();
		assertThat(invalidFields(request("a".repeat(101), "0901234567", "b".repeat(201), "c".repeat(501))))
			.containsExactlyInAnyOrder("recipientName", "addressLine", "note");
	}

	@Test
	void missingValues() {
		assertThat(invalidFields(new PlaceOrderRequest(null, null, null, " ", "", null, "", "\t", "  ")))
			.containsExactlyInAnyOrder("quoteId", "idempotencyKey", "paymentMethod", "recipientName", "phone",
					"addressLine", "ward", "province");
	}

	/** PostgreSQL không lưu được các ký tự này. Emoji là cặp đủ hai nửa nên hợp lệ. */
	@ParameterizedTest
	@ValueSource(strings = { "a\u0000b", "a\u0007b", "a\uD83Db", "a\uDE00b" })
	void unstorableCharactersAreRejected(String text) {
		assertThat(invalidFields(request(text, "0901234567", text, text)))
			.containsExactlyInAnyOrder("recipientName", "addressLine", "note");
		assertThat(invalidFields(request("Lan \uD83D\uDE00", "0901234567", "12", "\uD83D\uDE00"))).isEmpty();
	}

	/** Biểu thức kiểm lồng nhóm lặp sẽ chạy gần như vô tận với chuỗi này. */
	@Test
	void hostileNoteIsCheckedQuickly() {
		PlaceOrderRequest r = request("A", "0901234567", "12", "a" + "\n".repeat(100_000) + "\u0000b");

		assertThat(assertTimeoutPreemptively(Duration.ofSeconds(5), () -> invalidFields(r))).containsExactly("note");
	}

	@Test
	void toStringHidesPersonalData() {
		assertThat(request("Nguyễn Văn A", "0901234567", "12 Lê Lợi", null).toString())
			.doesNotContain("Nguyễn", "0901234567", "Lê Lợi");
	}

}
