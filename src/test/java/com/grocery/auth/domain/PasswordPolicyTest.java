package com.grocery.auth.domain;

import com.grocery.auth.domain.PasswordPolicy.Violation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

	@Test
	void minAndMaxLengthAreValid() {
		assertThat(PasswordPolicy.check("a".repeat(8))).isEmpty();
		assertThat(PasswordPolicy.check("a".repeat(128))).isEmpty();
	}

	@Test
	void vietnameseAndSurroundingSpacesAreValidAndNotTrimmed() {
		assertThat(PasswordPolicy.check(" Mật khẩu ")).isEmpty();
		assertThat(PasswordPolicy.check("        ")).isEmpty();
	}

	@Test
	void tooShort() {
		assertThat(PasswordPolicy.check("a".repeat(7))).contains(Violation.TOO_SHORT);
	}

	@Test
	void tooLong() {
		assertThat(PasswordPolicy.check("a".repeat(129))).contains(Violation.TOO_LONG);
	}

	@Test
	void nullOrEmptyIsRequired() {
		assertThat(PasswordPolicy.check(null)).contains(Violation.REQUIRED);
		assertThat(PasswordPolicy.check("")).contains(Violation.REQUIRED);
	}

	@Test
	void lengthCountsUtf16UnitsLikeBeanValidation() {
		// 4 emoji = 8 đơn vị UTF-16 → đủ 8 như @Size đếm
		assertThat(PasswordPolicy.check("😀😀😀😀")).isEmpty();
		assertThat(PasswordPolicy.check("😀😀😀")).contains(Violation.TOO_SHORT);
	}

	@Test
	void constantsMatchSpec() {
		assertThat(PasswordPolicy.MIN_LENGTH).isEqualTo(8);
		assertThat(PasswordPolicy.MAX_LENGTH).isEqualTo(128);
	}

}
