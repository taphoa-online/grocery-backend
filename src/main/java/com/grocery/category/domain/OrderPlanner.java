package com.grocery.category.domain;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.grocery.category.CategoryErrorCode.CATEGORY_ORDER_INVALID;

/** P8 — kiểm danh sách sắp xếp một cấp và tính vị trí mới (FR-010). */
public final class OrderPlanner {

	private OrderPlanner() {
	}

	/**
	 * Kết quả: hoặc {@code positions} (id → vị trí 0..n-1, theo thứ tự yêu cầu), hoặc {@code violation}.
	 */
	public record Result(Map<Long, Integer> positions, RuleViolation violation) {

		public boolean isValid() {
			return violation == null;
		}

	}

	/**
	 * Hợp lệ khi {@code requestedIds} chứa đúng mọi id của {@code currentIds}, mỗi id một lần, không
	 * {@code null}.
	 */
	public static Result plan(Collection<Long> currentIds, Collection<Long> requestedIds) {
		if (requestedIds == null || requestedIds.stream().anyMatch(Objects::isNull)) {
			return invalid();
		}
		Set<Long> requested = new HashSet<>(requestedIds);
		Set<Long> current = currentIds == null ? Set.of() : new HashSet<>(currentIds);
		if (requested.size() != requestedIds.size() || !requested.equals(current)) {
			return invalid();
		}
		Map<Long, Integer> positions = new LinkedHashMap<>();
		int pos = 0;
		for (Long id : requestedIds) {
			positions.put(id, pos++);
		}
		return new Result(positions, null);
	}

	private static Result invalid() {
		return new Result(Map.of(), RuleViolation.of(CATEGORY_ORDER_INVALID));
	}

}
