package com.grocery.common.error;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** P3 — plan.md §P3 (5 case). */
class FieldErrorOrderingTest {

	private static FieldErrorItem item(String field, String reason) {
		return new FieldErrorItem(field, reason, null, null);
	}

	private static List<String> keys(List<FieldErrorItem> items) {
		return items.stream().map(i -> i.field() + ":" + i.reason()).toList();
	}

	@Test // 1
	void sortsByFieldName() {
		assertThat(keys(FieldErrorOrdering.sort(List.of(item("price", "MIN"), item("name", "REQUIRED")))))
				.containsExactly("name:REQUIRED", "price:MIN");
	}

	@Test // 2
	void sameFieldSortedByReasonAndKept() {
		assertThat(keys(FieldErrorOrdering.sort(List.of(item("code", "TOO_LONG"), item("code", "INVALID_FORMAT")))))
				.containsExactly("code:INVALID_FORMAT", "code:TOO_LONG");
	}

	@Test // 3
	void comparesIndexesNumerically() {
		List<FieldErrorItem> input = List.of(item("items[10].quantity", "MIN"), item("items[2].quantity", "MIN"),
				item("items[1].quantity", "MIN"));
		assertThat(keys(FieldErrorOrdering.sort(input)))
				.containsExactly("items[1].quantity:MIN", "items[2].quantity:MIN", "items[10].quantity:MIN");
	}

	@Test // 4
	void nullOrEmptyGiveEmptyList() {
		assertThat(FieldErrorOrdering.sort(null)).isEmpty();
		assertThat(FieldErrorOrdering.sort(List.of())).isEmpty();
	}

	@Test // 4
	void nullFieldGoesFirstWithoutThrowing() {
		assertThat(keys(FieldErrorOrdering.sort(List.of(item("a", "X"), item(null, "X")))))
				.containsExactly("null:X", "a:X");
	}

	@Test // 5
	void keepsAllTenItemsAndDoesNotMutateInput() {
		List<FieldErrorItem> input = new ArrayList<>(
				IntStream.range(0, 10).mapToObj(i -> item("f" + (9 - i), "R")).toList());
		List<FieldErrorItem> copy = List.copyOf(input);

		List<FieldErrorItem> sorted = FieldErrorOrdering.sort(input);

		assertThat(sorted).hasSize(10);
		assertThat(sorted.getFirst().field()).isEqualTo("f0");
		assertThat(input).isEqualTo(copy);
	}

}
