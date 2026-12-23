package com.grocery.common.order;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;


/** Kiểm danh sách sắp xếp (danh mục trong một cấp, ảnh của một sản phẩm…) và tính vị trí mới. */
public final class OrderPlanner {

	private OrderPlanner() {
	}

	/**
	 * Vị trí mới id → 0..n-1 theo thứ tự yêu cầu; rỗng khi danh sách không hợp lệ. Hợp lệ khi
	 * {@code requestedIds} chứa đúng mọi id của {@code currentIds}, mỗi id một lần, không {@code null}.
	 */
	public static Optional<Map<Long, Integer>> plan(Collection<Long> currentIds, Collection<Long> requestedIds) {
		if (requestedIds == null || requestedIds.stream().anyMatch(Objects::isNull)) {
			return Optional.empty();
		}
		Set<Long> requested = new HashSet<>(requestedIds);
		Set<Long> current = currentIds == null ? Set.of() : new HashSet<>(currentIds);
		if (requested.size() != requestedIds.size() || !requested.equals(current)) {
			return Optional.empty();
		}
		Map<Long, Integer> positions = new LinkedHashMap<>();
		int pos = 0;
		for (Long id : requestedIds) {
			positions.put(id, pos++);
		}
		return Optional.of(positions);
	}

}
