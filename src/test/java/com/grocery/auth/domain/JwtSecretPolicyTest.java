package com.grocery.auth.domain;

import com.grocery.auth.domain.JwtSecretPolicy.Violation;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecretPolicyTest {

	static String base64Of(int bytes) {
		return Base64.getEncoder().encodeToString(new byte[bytes]);
	}

	@Test
	void thirtyTwoBytesOrMoreIsValid() {
		assertThat(JwtSecretPolicy.check(base64Of(32))).isEmpty();
		assertThat(JwtSecretPolicy.check(base64Of(64))).isEmpty();
	}

	@Test
	void surroundingWhitespaceIsIgnored() {
		assertThat(JwtSecretPolicy.check("  " + base64Of(32) + "\n")).isEmpty();
	}

	@Test
	void shorterThan256BitsIsTooShort() {
		assertThat(JwtSecretPolicy.check(base64Of(31))).contains(Violation.TOO_SHORT);
		assertThat(JwtSecretPolicy.check(base64Of(16))).contains(Violation.TOO_SHORT);
	}

	@Test
	void notBase64() {
		assertThat(JwtSecretPolicy.check("day-khong-phai-base64!!")).contains(Violation.NOT_BASE64);
	}

	@Test
	void missing() {
		assertThat(JwtSecretPolicy.check(null)).contains(Violation.MISSING);
		assertThat(JwtSecretPolicy.check("")).contains(Violation.MISSING);
		assertThat(JwtSecretPolicy.check("   ")).contains(Violation.MISSING);
	}

	@Test
	void keyBytesDecodesValidSecret() {
		assertThat(JwtSecretPolicy.keyBytes(" " + base64Of(32) + " ")).hasSize(32);
	}

	@Test
	void keyBytesRejectsInvalidSecret() {
		assertThatThrownBy(() -> JwtSecretPolicy.keyBytes(base64Of(31))).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> JwtSecretPolicy.keyBytes(null)).isInstanceOf(IllegalArgumentException.class);
	}

}
