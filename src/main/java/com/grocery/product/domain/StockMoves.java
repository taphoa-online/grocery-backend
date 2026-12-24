package com.grocery.product.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Tính số tồn mới khi đơn hàng lấy hàng ra hoặc trả hàng về. Khoá của mọi map là id sản phẩm. */
public final class StockMoves {

	/** Bằng giới hạn của cột {@code inventory.quantity}. */
	public static final int MAX_STOCK = 1_000_000;

	private StockMoves() {
	}

	/**
	 * Số tồn mới sau khi lấy {@code quantities}; rỗng nếu có bất kỳ sản phẩm nào không đủ hoặc không có trong
	 * {@code stocks} — lấy đủ cả nhóm hoặc không lấy gì.
	 */
	public static Optional<Map<Long, Integer>> take(Map<Long, Integer> stocks, Map<Long, Integer> quantities) {
		Map<Long, Integer> after = new HashMap<>();
		for (var entry : quantities.entrySet()) {
			int left = stocks.getOrDefault(entry.getKey(), 0) - requirePositive(entry.getValue());
			if (left < 0) {
				return Optional.empty();
			}
			after.put(entry.getKey(), left);
		}
		return Optional.of(after);
	}

	/**
	 * Số tồn mới sau khi trả {@code quantities}. Dừng ở {@link #MAX_STOCK}: huỷ đơn không được thất bại chỉ vì quản trị
	 * viên vừa nhập tồn sát giới hạn.
	 */
	public static Map<Long, Integer> giveBack(Map<Long, Integer> stocks, Map<Long, Integer> quantities) {
		Map<Long, Integer> after = new HashMap<>();
		quantities.forEach((id, quantity) -> after.put(id,
				Math.min(MAX_STOCK, stocks.getOrDefault(id, 0) + requirePositive(quantity))));
		return after;
	}

	private static int requirePositive(int quantity) {
		if (quantity < 1) {
			throw new IllegalArgumentException("Số lượng phải từ 1, nhận " + quantity);
		}
		return quantity;
	}

}
