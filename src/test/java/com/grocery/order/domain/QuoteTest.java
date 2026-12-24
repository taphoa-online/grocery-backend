package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuoteTest {

	private static final ShippingPolicy SHIPPING = new ShippingPolicy(20_000, 300_000L);

	private static QuoteLine line(long productId, long price, int quantity) {
		return new QuoteLine(productId, "Sản phẩm " + productId, "SP" + productId, "lon", price, quantity);
	}

	private static Quote quote(QuoteLine... lines) {
		return Quote.of(List.of(lines), SHIPPING);
	}

	@Test
	void sumsItemsAndFee() {
		Quote q = quote(line(1, 10_000, 2), line(2, 5_000, 3));

		assertThat(q.subtotal()).isEqualTo(35_000);
		assertThat(q.discountTotal()).isZero();
		assertThat(q.shippingFee()).isEqualTo(20_000);
		assertThat(q.grandTotal()).isEqualTo(55_000);
		assertThat(q.id()).matches("[0-9a-f]{64}");
	}

	@Test
	void sameContentGivesSameIdInAnyOrder() {
		assertThat(quote(line(1, 10_000, 2), line(2, 5_000, 3)).id())
			.isEqualTo(quote(line(2, 5_000, 3), line(1, 10_000, 2)).id());
	}

	@Test
	void anyChangeGivesNewId() {
		String id = quote(line(1, 10_000, 2)).id();

		assertThat(quote(line(1, 10_000, 3)).id()).as("số lượng").isNotEqualTo(id);
		assertThat(quote(line(1, 20_000, 1)).id()).as("giá đổi, tổng không đổi").isNotEqualTo(id);
		assertThat(quote(line(2, 10_000, 2)).id()).as("món khác cùng giá").isNotEqualTo(id);
		assertThat(Quote.of(List.of(line(1, 10_000, 2)), new ShippingPolicy(15_000, null)).id()).as("phí giao")
			.isNotEqualTo(id);
	}

	/** 1:23 và 12:3 không được cho cùng dấu vân tay. */
	@Test
	void numbersDoNotRunTogether() {
		assertThat(quote(line(1, 10_000, 23)).id()).isNotEqualTo(quote(line(12, 10_000, 3)).id());
	}

	@Test
	void largestOrderDoesNotOverflow() {
		List<QuoteLine> lines = LongStream.rangeClosed(1, 50).mapToObj(id -> line(id, 1_000_000_000, 99)).toList();

		assertThat(Quote.of(lines, SHIPPING).grandTotal()).isEqualTo(4_950_000_000_000L);
	}

	@Test
	void emptyOrderIsABug() {
		assertThatThrownBy(() -> quote()).isInstanceOf(IllegalArgumentException.class);
	}

}
