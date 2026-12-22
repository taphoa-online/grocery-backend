package com.grocery.category.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.grocery.category.CategoryErrorCode.CATEGORY_ORDER_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class OrderPlannerTest {

	private static void assertInvalid(OrderPlanner.Result result) {
		assertThat(result.isValid()).isFalse();
		assertThat(result.violation().code()).isEqualTo(CATEGORY_ORDER_INVALID);
	}

	@Test
	void reordersToRequestedPositions() {
		OrderPlanner.Result result = OrderPlanner.plan(List.of(1L, 2L, 3L), List.of(3L, 1L, 2L));

		assertThat(result.isValid()).isTrue();
		assertThat(result.positions()).containsExactly(entry(3L, 0), entry(1L, 1), entry(2L, 2));
	}

	@Test
	void sameOrderIsValid() {
		assertThat(OrderPlanner.plan(List.of(1L, 2L), List.of(1L, 2L)).positions())
			.containsExactly(entry(1L, 0), entry(2L, 1));
	}

	@Test
	void singleElement() {
		assertThat(OrderPlanner.plan(List.of(5L), List.of(5L)).positions()).containsExactly(entry(5L, 0));
	}

	@Test
	void bothEmptyIsValid() {
		OrderPlanner.Result result = OrderPlanner.plan(List.of(), List.of());
		assertThat(result.isValid()).isTrue();
		assertThat(result.positions()).isEmpty();
	}

	@Test
	void missingId() {
		assertInvalid(OrderPlanner.plan(List.of(1L, 2L, 3L), List.of(1L, 2L)));
	}

	@Test
	void unknownExtraId() {
		assertInvalid(OrderPlanner.plan(List.of(1L, 2L, 3L), List.of(1L, 2L, 3L, 9L)));
	}

	@Test
	void duplicatedId() {
		assertInvalid(OrderPlanner.plan(List.of(1L, 2L, 3L), List.of(1L, 1L, 2L, 3L)));
	}

	@Test
	void idFromOtherLevelReplacingOne() {
		assertInvalid(OrderPlanner.plan(List.of(1L, 2L, 3L), List.of(1L, 2L, 8L)));
	}

	@Test
	void nullRequested() {
		assertInvalid(OrderPlanner.plan(List.of(1L), null));
	}

	@Test
	void nullElement() {
		assertInvalid(OrderPlanner.plan(List.of(1L, 2L), Arrays.asList(1L, null)));
	}

}
