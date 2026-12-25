package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderActionTest {

	@Test
	void orderStatusMapsToAction() {
		assertThat(Arrays.stream(OrderStatus.values()).map(s -> OrderAction.toReach(s).orElse(null)).toList())
			.isEqualTo(Arrays.asList(null, OrderAction.CONFIRM, OrderAction.SHIP, OrderAction.COMPLETE,
					OrderAction.CANCEL));
	}

	@Test
	void onlyReceivedAndRefundedCanBeRecorded() {
		assertThat(OrderAction.toReach(PaymentStatus.SUCCEEDED)).contains(OrderAction.RECEIVE_PAYMENT);
		assertThat(OrderAction.toReach(PaymentStatus.REFUNDED)).contains(OrderAction.REFUND);
		for (PaymentStatus status : List.of(PaymentStatus.PENDING, PaymentStatus.FAILED)) {
			assertThat(OrderAction.toReach(status)).isEmpty();
		}
	}

}
