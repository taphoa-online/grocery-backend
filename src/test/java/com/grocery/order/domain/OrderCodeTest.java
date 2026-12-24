package com.grocery.order.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderCodeTest {

	@Test
	void buildsFromRandomIndexes() {
		int last = OrderCode.ALPHABET_SIZE - 1;

		assertThat(OrderCode.of(new int[] { 0, last, 1, 2, 3, 4, 5, 6 }).value()).isEqualTo("DH2Z345678");
		assertThat(OrderCode.ALPHABET_SIZE).isEqualTo(31);
		assertThat(OrderCode.ALPHABET).doesNotContain("0", "1", "I", "L", "O");
	}

	@Test
	void wrongIndexesAreABug() {
		assertThatThrownBy(() -> OrderCode.of(new int[7])).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> OrderCode.of(new int[] { 0, 0, 0, 0, 0, 0, 0, OrderCode.ALPHABET_SIZE }))
			.isInstanceOf(IndexOutOfBoundsException.class);
	}

	@ParameterizedTest
	@ValueSource(strings = { "DH7K2M9QXW", "dh7k2m9qxw", " DH 7K2M 9QXW ", "DH7K2M9QXW\u00A0" })
	void parsesWhatCustomersType(String raw) {
		assertThat(OrderCode.parse(raw)).contains(new OrderCode("DH7K2M9QXW"));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "7K2M9QXW", "DH7K2M9QX", "DH7K2M9QXWW", "DH7K2M9QX0", "DH7K2M9QX1", "DH7K2M9QXI",
			"DH7K2M9QXL", "DH7K2M9QXO", "XX7K2M9QXW", "DH7K2M9QX'" })
	void rejectsEverythingElse(String raw) {
		assertThat(OrderCode.parse(raw)).isEmpty();
	}

}
