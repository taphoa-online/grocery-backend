package com.grocery.order.domain;

import com.grocery.common.error.ErrorCodeSpec;
import com.grocery.common.error.RuleViolation;
import com.grocery.order.OrderErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static com.grocery.order.domain.PaymentMethod.BANK_TRANSFER;
import static com.grocery.order.domain.PaymentMethod.COD;
import static org.assertj.core.api.Assertions.assertThat;

class OrderRulesTest {

	private static final Quote QUOTE = Quote.of(List.of(new QuoteLine(1, "Coca", "SP1", "lon", 10_000, 1)),
			new ShippingPolicy(0, null));

	private static final List<PaymentMethod> COD_ONLY = List.of(COD);

	private static Optional<ErrorCodeSpec> code(Optional<RuleViolation> violation) {
		return violation.map(RuleViolation::code);
	}

	@Test
	void replayOnlyForSamePhone() {
		assertThat(OrderRules.checkReplay("0901234567", "0901234567")).isEmpty();
		assertThat(code(OrderRules.checkReplay("0901234567", "0901234568")))
			.contains(OrderErrorCode.ORDER_IDEMPOTENCY_CONFLICT);
	}

	@Test
	void cartMustHaveItemsAndAllBeBuyable() {
		assertThat(OrderRules.checkCart(1, true)).isEmpty();
		assertThat(code(OrderRules.checkCart(2, false))).contains(OrderErrorCode.ORDER_CART_NOT_READY);
		assertThat(code(OrderRules.checkCart(0, false))).as("giỏ rỗng báo trước")
			.contains(OrderErrorCode.ORDER_CART_EMPTY);
	}

	@Test
	void validOrderPasses() {
		assertThat(OrderRules.checkPlace(QUOTE.id(), QUOTE, COD, COD_ONLY, 0)).isEmpty();
	}

	@Test
	void oldOrMissingQuoteIsRejected() {
		assertThat(code(OrderRules.checkPlace("khac", QUOTE, COD, COD_ONLY, 0)))
			.contains(OrderErrorCode.ORDER_QUOTE_CHANGED);
		assertThat(code(OrderRules.checkPlace(null, QUOTE, COD, COD_ONLY, 0)))
			.contains(OrderErrorCode.ORDER_QUOTE_CHANGED);
	}

	@Test
	void thirdOpenOrderIsTheLast() {
		assertThat(OrderRules.checkPlace(QUOTE.id(), QUOTE, COD, COD_ONLY, 2)).isEmpty();
		assertThat(OrderRules.checkPlace(QUOTE.id(), QUOTE, COD, COD_ONLY, 3))
			.contains(new RuleViolation(OrderErrorCode.ORDER_OPEN_LIMIT_REACHED, Map.of("max", 3)));
	}

	@Test
	void severalViolationsReportInContractOrder() {
		assertThat(code(OrderRules.checkPlace("khac", QUOTE, BANK_TRANSFER, COD_ONLY, 9)))
			.contains(OrderErrorCode.ORDER_QUOTE_CHANGED);
		assertThat(code(OrderRules.checkPlace(QUOTE.id(), QUOTE, BANK_TRANSFER, COD_ONLY, 9)))
			.contains(OrderErrorCode.ORDER_PAYMENT_METHOD_UNAVAILABLE);
	}

	@Test
	void transferNeedsBankAccount() {
		assertThat(OrderRules.availableMethods(true)).containsExactly(COD, BANK_TRANSFER);
		assertThat(OrderRules.availableMethods(false)).containsExactly(COD);
	}

	@Test
	void onlyCancellingNeedsAReason() {
		assertThat(OrderRules.checkReason(OrderStatus.CANCELLED, "Khách đổi ý")).isEmpty();
		assertThat(OrderRules.checkReason(OrderStatus.SHIPPING, null)).isEmpty();
		assertThat(OrderRules.checkReason(OrderStatus.CANCELLED, null)).singleElement()
			.satisfies(e -> assertThat(e.field() + " " + e.reason()).isEqualTo("reason REQUIRED"));
	}

	@Test
	void versionMustMatch() {
		assertThat(OrderRules.checkVersion(2, 2)).isEmpty();
		assertThat(code(OrderRules.checkVersion(1, 2))).contains(OrderErrorCode.ORDER_VERSION_CONFLICT);
	}

	@ParameterizedTest
	@EnumSource(OrderErrorCode.class)
	void everyErrorCodeHasVietnameseMessage(OrderErrorCode code) throws IOException {
		Properties messages = new Properties();
		try (var in = new InputStreamReader(getClass().getResourceAsStream("/messages.properties"),
				StandardCharsets.UTF_8)) {
			messages.load(in);
		}
		assertThat(messages.getProperty(code.messageKey())).isNotBlank();
	}

}
