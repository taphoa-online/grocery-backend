package com.grocery.cart.domain;

import com.grocery.cart.CartErrorCode;
import com.grocery.cart.domain.AddPlan.AlreadyAdded;
import com.grocery.cart.domain.AddPlan.Rejected;
import com.grocery.cart.domain.AddPlan.SetQuantity;
import com.grocery.common.error.FieldErrorItem;
import com.grocery.common.error.RuleViolation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static com.grocery.cart.CartErrorCode.CART_ITEM_LIMIT_REACHED;
import static com.grocery.cart.CartErrorCode.CART_QUANTITY_LIMIT_REACHED;
import static com.grocery.cart.CartErrorCode.CART_STOCK_INSUFFICIENT;
import static org.assertj.core.api.Assertions.assertThat;

class CartRulesTest {

	private static final UUID KEY = UUID.fromString("5b0c0f5e-6d0f-4a52-9a53-0f7c1f0f8a11");

	private static final UUID OLD_KEY = UUID.fromString("00000000-0000-4000-8000-000000000001");

	private static final int PLENTY = 1_000_000;

	private static CartItemRow having(int quantity) {
		return new CartItemRow(1, quantity, 10_000, OLD_KEY);
	}

	private static AddPlan rejected(CartErrorCode code, int max) {
		return new Rejected(new RuleViolation(code, Map.of("max", max)));
	}

	@Test
	void newItemStartsWithRequestedQuantity() {
		assertThat(CartRules.planAdd(null, KEY, 2, 0, PLENTY)).isEqualTo(new SetQuantity(2));
	}

	@Test
	void existingItemAccumulates() {
		assertThat(CartRules.planAdd(having(2), KEY, 3, 1, PLENTY)).isEqualTo(new SetQuantity(5));
		assertThat(CartRules.planAdd(new CartItemRow(1, 2, 10_000, null), KEY, 3, 1, PLENTY)).as("chưa có khoá cũ")
			.isEqualTo(new SetQuantity(5));
	}

	@Test
	void sameKeyIsNotAddedTwice() {
		assertThat(CartRules.planAdd(having(2), OLD_KEY, 2, 1, PLENTY)).isEqualTo(new AlreadyAdded());
	}

	@Test
	void repeatedRequestSucceedsEvenWhenNothingMoreCouldBeAdded() {
		assertThat(CartRules.planAdd(having(99), OLD_KEY, 99, 50, 0)).isEqualTo(new AlreadyAdded());
	}

	@Test
	void fiftyItemsAtMost() {
		assertThat(CartRules.planAdd(null, KEY, 1, 49, PLENTY)).isEqualTo(new SetQuantity(1));
		assertThat(CartRules.planAdd(null, KEY, 1, 50, PLENTY)).isEqualTo(rejected(CART_ITEM_LIMIT_REACHED, 50));
		assertThat(CartRules.planAdd(having(1), KEY, 1, 50, PLENTY)).as("giỏ đầy nhưng món đã có")
			.isEqualTo(new SetQuantity(2));
	}

	@Test
	void ninetyNinePerItemAtMost() {
		assertThat(CartRules.planAdd(having(98), KEY, 1, 1, PLENTY)).isEqualTo(new SetQuantity(99));
		assertThat(CartRules.planAdd(having(99), KEY, 1, 1, PLENTY))
			.isEqualTo(rejected(CART_QUANTITY_LIMIT_REACHED, 99));
		assertThat(CartRules.planAdd(null, KEY, 100, 0, PLENTY)).isEqualTo(rejected(CART_QUANTITY_LIMIT_REACHED, 99));
	}

	@Test
	void accumulatedQuantityMustNotExceedStock() {
		assertThat(CartRules.planAdd(having(2), KEY, 1, 1, 3)).isEqualTo(new SetQuantity(3));
		assertThat(CartRules.planAdd(having(2), KEY, 2, 1, 3)).isEqualTo(rejected(CART_STOCK_INSUFFICIENT, 3));
		assertThat(CartRules.planAdd(null, KEY, 1, 0, 0)).isEqualTo(rejected(CART_STOCK_INSUFFICIENT, 0));
	}

	@Test
	void severalViolationsReportInContractOrder() {
		assertThat(CartRules.planAdd(null, KEY, 100, 50, 0)).isEqualTo(rejected(CART_ITEM_LIMIT_REACHED, 50));
		assertThat(CartRules.planAdd(having(99), KEY, 1, 50, 0)).isEqualTo(rejected(CART_QUANTITY_LIMIT_REACHED, 99));
	}

	@Test
	void checkQuantityAgainstStock() {
		assertThat(CartRules.checkQuantity(2, 3)).isEmpty();
		assertThat(CartRules.checkQuantity(3, 3)).isEmpty();
		assertThat(CartRules.checkQuantity(4, 3))
			.contains(new RuleViolation(CART_STOCK_INSUFFICIENT, Map.of("max", 3)));
		assertThat(CartRules.checkQuantity(1, 0))
			.contains(new RuleViolation(CART_STOCK_INSUFFICIENT, Map.of("max", 0)));
	}

	@Test
	void onlyStockViolationTellsHowManyAreLeft() {
		assertThat(CartRules.fieldErrors(new RuleViolation(CART_STOCK_INSUFFICIENT, Map.of("max", 3))))
			.containsExactly(new FieldErrorItem("quantity", "MAX", Map.of("max", 3), null));
		assertThat(CartRules.fieldErrors(new RuleViolation(CART_ITEM_LIMIT_REACHED, Map.of("max", 50)))).isEmpty();
		assertThat(CartRules.fieldErrors(new RuleViolation(CART_QUANTITY_LIMIT_REACHED, Map.of("max", 99)))).isEmpty();
	}

	@ParameterizedTest
	@EnumSource(CartErrorCode.class)
	void everyErrorCodeHasVietnameseMessage(CartErrorCode code) throws IOException {
		Properties messages = new Properties();
		try (var in = new InputStreamReader(getClass().getResourceAsStream("/messages.properties"),
				StandardCharsets.UTF_8)) {
			messages.load(in);
		}
		assertThat(messages.getProperty(code.messageKey())).isNotBlank();
	}

}
