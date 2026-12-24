package com.grocery.common.text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PhonesTest {

	@ParameterizedTest
	@ValueSource(strings = { "0901234567", "+84901234567", "84901234567", "+84 90 123 4567", "090.123.4567",
			"(090) 123-4567", "+84 (0)90 123 4567", " 0901234567 ", "090\u00A01234567" })
	void sameNumberInManyStyles(String raw) {
		assertThat(Phones.normalize(raw)).isEqualTo("0901234567").matches(Phones.PATTERN);
	}

	/** 084… là đầu số di động thật, không được nhầm với mã nước 84. */
	@Test
	void prefix084IsNotCountryCode() {
		assertThat(Phones.normalize("0841234567")).isEqualTo("0841234567").matches(Phones.PATTERN);
		assertThat(Phones.normalize("+84841234567")).isEqualTo("0841234567");
	}

	@ParameterizedTest
	@ValueSource(strings = { "0281234567", "090123456", "09012345678", "090123456a", "+1 202 555 0100", "0101234567",
			"٠٩٠١٢٣٤٥٦٧", "0901234567\u0000", "8412345678" })
	void wrongNumbersFailThePattern(String raw) {
		assertThat(Phones.normalize(raw)).doesNotMatch(Phones.PATTERN);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", " .-() " })
	void blankIsNull(String raw) {
		assertThat(Phones.normalize(raw)).isNull();
	}

	@Test
	void masksForLogs() {
		assertThat(Phones.mask("0901234567")).isEqualTo("090****567");
		assertThat(Phones.mask("so-la")).isEqualTo("***");
		assertThat(Phones.mask(null)).isEqualTo("***");
	}

}
