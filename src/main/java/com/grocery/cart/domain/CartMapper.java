package com.grocery.cart.domain;

import com.grocery.cart.dto.CartItemResponse;
import com.grocery.cart.dto.CartResponse;
import com.grocery.product.domain.SellableProduct;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Dựng giỏ hàng trả về. Không bao giờ chứa id, SKU hay số tồn. */
public final class CartMapper {

	private CartMapper() {
	}

	/** Khách chưa có giỏ. */
	public static CartResponse empty() {
		return toResponse(List.of(), Map.of(), null);
	}

	/**
	 * @param rows     các món, đúng thứ tự hiển thị
	 * @param products sản phẩm theo id; món có sản phẩm vừa bị xoá (không có ở đây) được bỏ qua
	 */
	public static CartResponse toResponse(List<CartItemRow> rows, Map<Long, SellableProduct> products,
			Instant expiresAt) {
		List<CartItemResponse> items = rows.stream()
			.filter(row -> products.containsKey(row.productId()))
			.map(row -> toItem(row, products.get(row.productId())))
			.toList();
		int totalQuantity = items.stream().mapToInt(CartItemResponse::quantity).sum();
		long subtotal = items.stream().filter(CartMapper::isAvailable).mapToLong(CartItemResponse::lineTotal).sum();
		boolean ready = !items.isEmpty() && items.stream().allMatch(CartMapper::isAvailable);
		return new CartResponse(items, items.size(), totalQuantity, subtotal, ready, expiresAt);
	}

	private static CartItemResponse toItem(CartItemRow row, SellableProduct p) {
		ItemStatus status = ItemStatus.of(p.visible(), p.stock(), row.quantity());
		Long price = status == ItemStatus.UNAVAILABLE ? null : (Long) p.price();
		Long previousPrice = price == null || price == row.priceWhenAdded() ? null : (Long) row.priceWhenAdded();
		Long lineTotal = status == ItemStatus.AVAILABLE ? (Long) (p.price() * row.quantity()) : null;
		return new CartItemResponse(p.slug(), p.name(), p.unit(), p.imageUrl(), row.quantity(), status, price,
				previousPrice, lineTotal);
	}

	private static boolean isAvailable(CartItemResponse item) {
		return item.status() == ItemStatus.AVAILABLE;
	}

}
