package com.grocery.product.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ProductSearchTest {

	@Test
	void searchTextFoldsNameAndLowercasesSku() {
		assertThat(ProductSearch.searchText("Đường Phèn", "SP-A1", "12345678")).isEqualTo("duong phen\nsp-a1\n12345678");
	}

	@Test
	void searchTextWithoutBarcode() {
		assertThat(ProductSearch.searchText("Muối", "SP1", null)).isEqualTo("muoi\nsp1");
	}

	@Test
	void patternFoldsAndNormalizesKeyword() {
		assertThat(ProductSearch.likePattern("  Nước   MẮM ")).isEqualTo("%nuoc mam%");
	}

	@Test
	void patternEscapesWildcards() {
		assertThat(ProductSearch.likePattern("50%")).isEqualTo("%50\\%%");
		assertThat(ProductSearch.likePattern("a_b")).isEqualTo("%a\\_b%");
		assertThat(ProductSearch.likePattern("a\\b")).isEqualTo("%a\\\\b%");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "\t" })
	void blankKeywordMeansNoFilter(String keyword) {
		assertThat(ProductSearch.likePattern(keyword)).isNull();
	}

}
