package com.grocery.cart.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ItemStatusTest {

	@ParameterizedTest(name = "hiện={0}, tồn={1}, trong giỏ={2} → {3}")
	@CsvSource({ "true, 10, 2, AVAILABLE", "true, 2, 2, AVAILABLE", "true, 1, 2, INSUFFICIENT_STOCK",
			"true, 0, 1, OUT_OF_STOCK", "false, 10, 2, UNAVAILABLE", "false, 0, 2, UNAVAILABLE",
			"false, 1, 2, UNAVAILABLE" })
	void of(boolean visible, int stock, int quantity, ItemStatus expected) {
		assertThat(ItemStatus.of(visible, stock, quantity)).isEqualTo(expected);
	}

}
