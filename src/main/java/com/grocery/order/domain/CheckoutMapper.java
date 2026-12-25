package com.grocery.order.domain;

import com.grocery.cart.domain.CartItemRow;
import com.grocery.cart.dto.CartResponse;
import com.grocery.order.dto.CheckoutResponse;
import com.grocery.product.domain.SellableProduct;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Từ giỏ hàng sang bảng tính tiền và trang thanh toán. */
public final class CheckoutMapper {

	private CheckoutMapper() {
	}

	/** Bảng tính tiền theo giá hiện tại; rỗng khi giỏ chưa đặt được (giỏ trống hoặc có món chưa mua được). */
	public static Optional<Quote> quote(CartResponse cart, List<CartItemRow> rows,
			Map<Long, SellableProduct> products, ShippingPolicy shipping) {
		return cart.readyToCheckout() ? Optional.of(Quote.of(lines(rows, products), shipping)) : Optional.empty();
	}

	/** Món có sản phẩm vừa bị xoá được bỏ qua, như trong giỏ. */
	private static List<QuoteLine> lines(List<CartItemRow> rows, Map<Long, SellableProduct> products) {
		return rows.stream().filter(row -> products.containsKey(row.productId())).map(row -> {
			SellableProduct p = products.get(row.productId());
			return new QuoteLine(p.id(), p.name(), p.sku(), p.unit(), p.price(), row.quantity());
		}).toList();
	}

	public static CheckoutResponse toResponse(CartResponse cart, Optional<Quote> quote, ShippingPolicy shipping,
			List<PaymentMethod> methods) {
		return new CheckoutResponse(quote.map(Quote::id).orElse(null), cart.items(), cart.subtotal(),
				quote.map(Quote::discountTotal).orElse(0L), quote.map(Quote::shippingFee).orElse(null),
				quote.map(Quote::grandTotal).orElse(null), shipping.freeFrom(), quote.isPresent(), methods);
	}

}
