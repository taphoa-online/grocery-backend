package com.grocery.common.security;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretTokensTest {

	static byte[] bytes(int n, int fill) {
		byte[] b = new byte[n];
		Arrays.fill(b, (byte) fill);
		return b;
	}

	@Nested
	class Encode {

		@Test
		void thirtyTwoBytesGiveFortyThreeUrlSafeChars() {
			String token = SecretTokens.encode(bytes(32, 0xFF));
			assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]{43}");
		}

		@Test
		void differentBytesGiveDifferentTokens() {
			assertThat(SecretTokens.encode(bytes(32, 1))).isNotEqualTo(SecretTokens.encode(bytes(32, 2)));
		}

		@Test
		void wrongLengthIsRejected() {
			assertThatThrownBy(() -> SecretTokens.encode(bytes(31, 1))).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> SecretTokens.encode(bytes(33, 1))).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> SecretTokens.encode(null)).isInstanceOf(IllegalArgumentException.class);
		}

	}

	@Nested
	class Hash {

		@Test
		void standardSha256Vector() {
			assertThat(SecretTokens.hash("abc"))
				.isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
		}

		@Test
		void isLowercaseHexOf64Chars() {
			assertThat(SecretTokens.hash(SecretTokens.encode(bytes(32, 7)))).matches("[0-9a-f]{64}");
		}

		@Test
		void nullIsRejected() {
			assertThatThrownBy(() -> SecretTokens.hash(null)).isInstanceOf(IllegalArgumentException.class);
		}

	}

	@Nested
	class WellFormed {

		@Test
		void generatedTokenIsWellFormed() {
			assertThat(SecretTokens.isWellFormed(SecretTokens.encode(bytes(32, 0x5A)))).isTrue();
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = { "   ", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
				"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA+",
				"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA/", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
				"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA " })
		void garbageIsRejected(String token) {
			assertThat(SecretTokens.isWellFormed(token)).isFalse();
		}

	}

}
