package com.grocery.product.domain;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockMovesTest {

	private static final Map<Long, Integer> STOCKS = Map.of(1L, 5, 2L, 3, 3L, 0);

	@Test
	void takesOnlyRequestedProducts() {
		assertThat(StockMoves.take(STOCKS, Map.of(1L, 2, 2L, 1))).contains(Map.of(1L, 3, 2L, 2));
	}

	@Test
	void canTakeTheLastUnit() {
		assertThat(StockMoves.take(STOCKS, Map.of(2L, 3))).contains(Map.of(2L, 0));
	}

	@Test
	void oneMissingProductRejectsTheWholeGroup() {
		assertThat(StockMoves.take(STOCKS, Map.of(1L, 1, 2L, 4))).isEmpty();
		assertThat(StockMoves.take(STOCKS, Map.of(3L, 1))).as("hết hàng").isEmpty();
		assertThat(StockMoves.take(STOCKS, Map.of(9L, 1))).as("không có dòng tồn").isEmpty();
	}

	@Test
	void givesBack() {
		assertThat(StockMoves.giveBack(STOCKS, Map.of(1L, 2, 3L, 1))).isEqualTo(Map.of(1L, 7, 3L, 1));
	}

	@Test
	void giveBackStopsAtColumnLimit() {
		assertThat(StockMoves.giveBack(Map.of(1L, 999_999), Map.of(1L, 1))).isEqualTo(Map.of(1L, 1_000_000));
		assertThat(StockMoves.giveBack(Map.of(1L, 999_999), Map.of(1L, 2))).isEqualTo(Map.of(1L, 1_000_000));
	}

	@Test
	void nothingToMove() {
		assertThat(StockMoves.take(STOCKS, Map.of())).contains(Map.of());
		assertThat(StockMoves.giveBack(STOCKS, Map.of())).isEmpty();
	}

	/** Số âm sẽ biến lấy hàng thành cộng tồn. */
	@Test
	void nonPositiveQuantityIsABug() {
		assertThatThrownBy(() -> StockMoves.take(STOCKS, Map.of(1L, 0))).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> StockMoves.take(STOCKS, Map.of(1L, -1))).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> StockMoves.giveBack(STOCKS, Map.of(1L, -1)))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
