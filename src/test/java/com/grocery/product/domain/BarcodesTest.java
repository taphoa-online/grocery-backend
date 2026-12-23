package com.grocery.product.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class BarcodesTest {

	@Test
	void trims() {
		assertThat(Barcodes.normalize(" 8935049500000 ")).isEqualTo("8935049500000");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "  ", "\n" })
	void blankMeansNoBarcode(String raw) {
		assertThat(Barcodes.normalize(raw)).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "12345678", "12345678901234", "00000000" })
	void valid(String barcode) {
		assertThat(barcode).matches(Barcodes.PATTERN);
	}

	@ParameterizedTest
	@ValueSource(strings = { "1234567", "123456789012345", "1234567A", "1234 5678", "\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668" })
	void invalid(String barcode) {
		assertThat(barcode).doesNotMatch(Barcodes.PATTERN);
	}

}
