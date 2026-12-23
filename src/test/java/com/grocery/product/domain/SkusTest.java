package com.grocery.product.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SkusTest {

	@Test
	void trimsAndUppercases() {
		assertThat(Skus.normalize(" sp-1 ")).isEqualTo("SP-1");
		assertThat(Skus.normalize("i")).isEqualTo("I");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "\t\u00A0" })
	void blankMeansGenerate(String raw) {
		assertThat(Skus.normalize(raw)).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "SP000001", "a.b_c-1", "7UP" })
	void validAfterNormalize(String raw) {
		assertThat(Skus.normalize(raw)).matches(Skus.PATTERN);
	}

	@ParameterizedTest
	@ValueSource(strings = { "SP 1", "ĐƯỜNG", "a/b", "sp#1", "x\ny" })
	void invalidAfterNormalize(String raw) {
		assertThat(Skus.normalize(raw)).doesNotMatch(Skus.PATTERN);
	}

	@Test
	void generatesPaddedCode() {
		assertThat(Skus.generate(1)).isEqualTo("SP000001");
		assertThat(Skus.generate(999_999)).isEqualTo("SP999999");
		assertThat(Skus.generate(1_000_000)).isEqualTo("SP1000000");
	}

	@Test
	void generatedCodeIsAlwaysValid() {
		assertThat(Skus.generate(Long.MAX_VALUE)).matches(Skus.PATTERN).hasSizeLessThanOrEqualTo(Skus.MAX_LENGTH);
	}

}
