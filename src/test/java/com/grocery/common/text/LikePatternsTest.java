package com.grocery.common.text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class LikePatternsTest {

	@Test
	void patternFoldsAndNormalizesKeyword() {
		assertThat(LikePatterns.contains("  Nước   MẮM ")).isEqualTo("%nuoc mam%");
	}

	@Test
	void patternEscapesWildcards() {
		assertThat(LikePatterns.contains("50%")).isEqualTo("%50\\%%");
		assertThat(LikePatterns.contains("a_b")).isEqualTo("%a\\_b%");
		assertThat(LikePatterns.contains("a\\b")).isEqualTo("%a\\\\b%");
	}

	@Test
	void controlCharactersAreDropped() {
		assertThat(LikePatterns.contains("nuoc\u0000mam\u0007")).isEqualTo("%nuoc mam%");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "\t", "\u0000" })
	void blankKeywordMeansNoFilter(String keyword) {
		assertThat(LikePatterns.contains(keyword)).isNull();
	}

}
