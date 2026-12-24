package com.grocery.cart.domain;

import com.grocery.cart.dto.CartItemResponse;
import com.grocery.cart.dto.CartResponse;
import com.grocery.product.domain.SellableProduct;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class CartMapperTest {

	private static final Instant EXPIRES = Instant.parse("2027-01-23T08:00:00Z");

	private static CartItemRow row(long productId, int quantity, long priceWhenAdded) {
		return new CartItemRow(productId, quantity, priceWhenAdded, null);
	}

	private static SellableProduct product(long id, long price, boolean visible, int stock) {
		return new SellableProduct(id, "sp-" + id, "Sản phẩm " + id, "SP" + id, "lon", "/api/images/" + id + ".jpg", price,
				visible, stock);
	}

	private static CartResponse map(List<CartItemRow> rows, SellableProduct... products) {
		return CartMapper.toResponse(rows,
				Arrays.stream(products).collect(Collectors.toMap(SellableProduct::id, p -> p)), EXPIRES);
	}

	@Test
	void availableItemsAreSummedInOrder() {
		CartResponse cart = map(List.of(row(2, 3, 5_000), row(1, 2, 10_000)), product(1, 10_000, true, 10),
				product(2, 5_000, true, 3));

		assertThat(cart.items()).containsExactly(
				new CartItemResponse("sp-2", "Sản phẩm 2", "lon", "/api/images/2.jpg", 3, ItemStatus.AVAILABLE, 5_000L,
						null, 15_000L),
				new CartItemResponse("sp-1", "Sản phẩm 1", "lon", "/api/images/1.jpg", 2, ItemStatus.AVAILABLE, 10_000L,
						null, 20_000L));
		assertThat(cart.itemCount()).isEqualTo(2);
		assertThat(cart.totalQuantity()).isEqualTo(5);
		assertThat(cart.subtotal()).isEqualTo(35_000);
		assertThat(cart.readyToCheckout()).isTrue();
		assertThat(cart.expiresAt()).isEqualTo(EXPIRES);
	}

	/** Giá trên 127 để bắt lỗi so sánh hai {@code Long} bằng {@code ==}. */
	@Test
	void changedPriceUsesNewPriceAndShowsOldOne() {
		CartItemResponse item = map(List.of(row(1, 2, 10_000)), product(1, 12_000, true, 10)).items().getFirst();

		assertThat(item.price()).isEqualTo(12_000);
		assertThat(item.previousPrice()).isEqualTo(10_000);
		assertThat(item.lineTotal()).isEqualTo(24_000);
		assertThat(map(List.of(row(1, 2, 12_000)), product(1, 12_000, true, 10)).items().getFirst().previousPrice())
			.isNull();
	}

	@Test
	void itemsThatCannotBeBoughtAreKeptButNotCounted() {
		CartResponse cart = map(List.of(row(1, 1, 10_000), row(2, 5, 10_000), row(3, 1, 10_000), row(4, 1, 9_000)),
				product(1, 10_000, true, 1), product(2, 10_000, true, 4), product(3, 10_000, true, 0),
				product(4, 10_000, false, 9));

		assertThat(cart.items()).extracting(CartItemResponse::status)
			.containsExactly(ItemStatus.AVAILABLE, ItemStatus.INSUFFICIENT_STOCK, ItemStatus.OUT_OF_STOCK,
					ItemStatus.UNAVAILABLE);
		assertThat(cart.items()).extracting(CartItemResponse::price).containsExactly(10_000L, 10_000L, 10_000L, null);
		assertThat(cart.items()).extracting(CartItemResponse::lineTotal).containsExactly(10_000L, null, null, null);
		assertThat(cart.items().getLast().previousPrice()).as("món ẩn không lộ giá đổi").isNull();
		assertThat(cart.itemCount()).isEqualTo(4);
		assertThat(cart.totalQuantity()).isEqualTo(8);
		assertThat(cart.subtotal()).isEqualTo(10_000);
		assertThat(cart.readyToCheckout()).isFalse();
	}

	@Test
	void nothingAvailableMeansZeroSubtotal() {
		CartResponse cart = map(List.of(row(1, 1, 10_000)), product(1, 10_000, true, 0));

		assertThat(cart.subtotal()).isZero();
		assertThat(cart.readyToCheckout()).isFalse();
	}

	@Test
	void emptyCart() {
		assertThat(CartMapper.empty()).isEqualTo(new CartResponse(List.of(), 0, 0, 0, false, null));
		assertThat(map(List.of())).isEqualTo(new CartResponse(List.of(), 0, 0, 0, false, EXPIRES));
	}

	@Test
	void productDeletedBetweenTwoReadsIsSkipped() {
		CartResponse cart = map(List.of(row(1, 1, 10_000), row(2, 1, 10_000)), product(2, 10_000, true, 1));

		assertThat(cart.items()).extracting(CartItemResponse::slug).containsExactly("sp-2");
		assertThat(cart.itemCount()).isEqualTo(1);
	}

	@Test
	void missingImageStaysNull() {
		SellableProduct noImage = new SellableProduct(1, "muoi", "Muối", "SP1", "gói", null, 5_000, true, 1);

		assertThat(map(List.of(row(1, 1, 5_000)), noImage).items().getFirst().imageUrl()).isNull();
	}

	@Test
	void largestCartDoesNotOverflow() {
		List<CartItemRow> rows = LongStream.rangeClosed(1, CartRules.MAX_ITEMS)
			.mapToObj(id -> row(id, CartRules.MAX_QUANTITY, 1_000_000_000))
			.toList();
		Map<Long, SellableProduct> products = LongStream.rangeClosed(1, CartRules.MAX_ITEMS)
			.boxed()
			.collect(Collectors.toMap(id -> id, id -> product(id, 1_000_000_000, true, 1_000_000)));

		assertThat(CartMapper.toResponse(rows, products, EXPIRES).subtotal()).isEqualTo(4_950_000_000_000L);
	}

	/** Thêm trường mới vào API công khai phải là quyết định có chủ đích: không lộ id, SKU, số tồn. */
	@Test
	void exposesOnlyAgreedFields() {
		assertThat(names(CartItemResponse.class)).containsExactlyInAnyOrder("slug", "name", "unit", "imageUrl",
				"quantity", "status", "price", "previousPrice", "lineTotal");
		assertThat(names(CartResponse.class)).containsExactlyInAnyOrder("items", "itemCount", "totalQuantity",
				"subtotal", "readyToCheckout", "expiresAt");
	}

	private static List<String> names(Class<?> type) {
		return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
	}

}
