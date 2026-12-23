package com.grocery.common.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

	@ParameterizedTest
	@CsvSource({ "0,20,0", "1,20,1", "20,20,1", "21,20,2", "10000,100,100", "5,1,5" })
	void totalPagesRoundsUp(long totalItems, int size, long expected) {
		assertThat(PageResponse.totalPages(totalItems, size)).isEqualTo(expected);
	}

	@Test
	void keepsItemsAndPosition() {
		PageResponse<String> page = PageResponse.of(List.of("a", "b"), 3, 2, 6);

		assertThat(page).isEqualTo(new PageResponse<>(List.of("a", "b"), 3, 2, 6, 3));
	}

}
