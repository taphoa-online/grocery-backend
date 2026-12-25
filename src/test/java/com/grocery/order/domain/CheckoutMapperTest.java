package com.grocery.order.domain;

import com.grocery.cart.domain.CartItemRow;
import com.grocery.cart.domain.CartMapper;
import com.grocery.cart.dto.CartResponse;
import com.grocery.order.dto.CheckoutResponse;
import com.grocery.product.domain.SellableProduct;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutMapperTest {

	private static final ShippingPolicy SHIPPING = new ShippingPolicy(20_000, 300_000L);

	private static final List<PaymentMethod> METHODS = List.of(PaymentMethod.COD);

	/** Giá lúc thêm vào giỏ cố ý khác giá hiện tại. */
	private static CartItemRow row(long productId, int quantity) {
		return new CartItemRow(productId, quantity, 1, null);
	}

	private static SellableProduct product(long id, int stock) {
		return new SellableProduct(id, "sp-" + id, "Sản phẩm " + id, "SP" + id, "lon", null, 10_000, true, stock);
	}

	private record Result(Optional<Quote> quote, CheckoutResponse response) {
	}

	private static Result checkout(List<CartItemRow> rows, SellableProduct... products) {
		Map<Long, SellableProduct> byId = Arrays.stream(products)
			.collect(Collectors.toMap(SellableProduct::id, p -> p));
		CartResponse cart = CartMapper.toResponse(rows, byId, null);
		Optional<Quote> quote = CheckoutMapper.quote(cart, rows, byId, SHIPPING);
		return new Result(quote, CheckoutMapper.toResponse(cart, quote, SHIPPING, METHODS));
	}

	@Test
	void readyCartIsPricedWithCurrentPrices() {
		Result r = checkout(List.of(row(2, 1), row(1, 3)), product(1, 5), product(2, 5));

		assertThat(r.quote().orElseThrow().lines()).containsExactly(
				new QuoteLine(2, "Sản phẩm 2", "SP2", "lon", 10_000, 1),
				new QuoteLine(1, "Sản phẩm 1", "SP1", "lon", 10_000, 3));
		assertThat(r.response().quoteId()).isEqualTo(r.quote().orElseThrow().id());
		assertThat(r.response().subtotal()).isEqualTo(40_000);
		assertThat(r.response().shippingFee()).isEqualTo(20_000);
		assertThat(r.response().grandTotal()).isEqualTo(60_000);
		assertThat(r.response().freeShippingFrom()).isEqualTo(300_000);
		assertThat(r.response().readyToCheckout()).isTrue();
		assertThat(r.response().paymentMethods()).containsExactly(PaymentMethod.COD);
	}

	@Test
	void cartWithUnavailableItemHasNoQuoteButStillShowsItems() {
		Result r = checkout(List.of(row(1, 3), row(2, 1)), product(1, 2), product(2, 5));

		assertThat(r.quote()).isEmpty();
		assertThat(r.response().quoteId()).isNull();
		assertThat(r.response().items()).hasSize(2);
		assertThat(r.response().subtotal()).isEqualTo(10_000);
		assertThat(r.response().shippingFee()).isNull();
		assertThat(r.response().grandTotal()).isNull();
		assertThat(r.response().readyToCheckout()).isFalse();
	}

	@Test
	void emptyCart() {
		Result r = checkout(List.of());

		assertThat(r.quote()).isEmpty();
		assertThat(r.response().items()).isEmpty();
		assertThat(r.response().readyToCheckout()).isFalse();
	}

	@Test
	void deletedProductIsSkippedLikeInTheCart() {
		assertThat(checkout(List.of(row(1, 1), row(9, 1)), product(1, 5)).quote().orElseThrow().lines())
			.extracting(QuoteLine::productId)
			.containsExactly(1L);
		assertThat(checkout(List.of(row(9, 1))).quote()).isEmpty();
	}

}
