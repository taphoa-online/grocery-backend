package com.grocery.order.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.order.OrderErrorCode;
import com.grocery.order.domain.OrderDecision.Change;
import com.grocery.order.domain.OrderDecision.Nothing;
import com.grocery.order.domain.OrderDecision.Rejected;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static com.grocery.order.domain.OrderAction.CANCEL;
import static com.grocery.order.domain.OrderAction.COMPLETE;
import static com.grocery.order.domain.OrderAction.CONFIRM;
import static com.grocery.order.domain.OrderAction.RECEIVE_PAYMENT;
import static com.grocery.order.domain.OrderAction.REFUND;
import static com.grocery.order.domain.OrderAction.SHIP;
import static org.assertj.core.api.Assertions.assertThat;

class OrderFlowTest {

	private static OrderState state(String text) {
		String[] p = text.split("/");
		return new OrderState(OrderStatus.valueOf(p[0]), PaymentMethod.valueOf(p[1]), PaymentStatus.valueOf(p[2]));
	}

	private static final OrderDecision INVALID = new Rejected(
			RuleViolation.of(OrderErrorCode.ORDER_INVALID_TRANSITION));

	/** Mọi trạng thái × cách trả × tiền, kể cả tổ hợp không thể xảy ra. */
	private static List<OrderState> everyState() {
		List<OrderState> out = new ArrayList<>();
		for (OrderStatus s : OrderStatus.values()) {
			for (PaymentMethod m : PaymentMethod.values()) {
				for (PaymentStatus p : PaymentStatus.values()) {
					out.add(new OrderState(s, m, p));
				}
			}
		}
		return out;
	}

	@ParameterizedTest(name = "{0} + {1} → {2}, tiền {3}")
	@CsvSource({ "PENDING/COD/PENDING, CONFIRM, CONFIRMED, PENDING, CONFIRMED, false",
			"PENDING/BANK_TRANSFER/PENDING, RECEIVE_PAYMENT, CONFIRMED, SUCCEEDED, PAYMENT_RECEIVED, false",
			"CONFIRMED/COD/PENDING, SHIP, SHIPPING, PENDING, SHIPPED, false",
			"CONFIRMED/BANK_TRANSFER/SUCCEEDED, SHIP, SHIPPING, SUCCEEDED, SHIPPED, false",
			"SHIPPING/COD/PENDING, COMPLETE, COMPLETED, SUCCEEDED, COMPLETED, false",
			"SHIPPING/BANK_TRANSFER/SUCCEEDED, COMPLETE, COMPLETED, SUCCEEDED, COMPLETED, false",
			"PENDING/COD/PENDING, CANCEL, CANCELLED, FAILED, CANCELLED, true",
			"PENDING/BANK_TRANSFER/PENDING, CANCEL, CANCELLED, FAILED, CANCELLED, true",
			"CONFIRMED/COD/PENDING, CANCEL, CANCELLED, FAILED, CANCELLED, true",
			"CONFIRMED/BANK_TRANSFER/SUCCEEDED, CANCEL, CANCELLED, SUCCEEDED, CANCELLED, true",
			"SHIPPING/COD/PENDING, CANCEL, CANCELLED, FAILED, CANCELLED, true",
			"SHIPPING/BANK_TRANSFER/SUCCEEDED, CANCEL, CANCELLED, SUCCEEDED, CANCELLED, true",
			"CANCELLED/BANK_TRANSFER/FAILED, RECEIVE_PAYMENT, CANCELLED, SUCCEEDED, PAYMENT_RECEIVED, false",
			"CANCELLED/BANK_TRANSFER/SUCCEEDED, REFUND, CANCELLED, REFUNDED, REFUNDED, false" })
	void adminTransitions(String from, OrderAction action, OrderStatus status, PaymentStatus payment, OrderEvent event,
			boolean returnStock) {
		assertThat(OrderFlow.decide(state(from), action, OrderActor.ADMIN))
			.isEqualTo(new Change(status, payment, event, returnStock));
	}

	/** Danh sách đầy đủ thao tác của quản trị viên ở mọi trạng thái có thật; thao tác ngoài danh sách bị từ chối. */
	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource(delimiter = '|', textBlock = """
			PENDING/COD/PENDING             | CONFIRM CANCEL
			PENDING/BANK_TRANSFER/PENDING   | CANCEL RECEIVE_PAYMENT
			CONFIRMED/COD/PENDING           | SHIP CANCEL
			CONFIRMED/BANK_TRANSFER/SUCCEEDED | SHIP CANCEL
			SHIPPING/COD/PENDING            | COMPLETE CANCEL
			SHIPPING/BANK_TRANSFER/SUCCEEDED | COMPLETE CANCEL
			COMPLETED/COD/SUCCEEDED         | ''
			COMPLETED/BANK_TRANSFER/SUCCEEDED | ''
			CANCELLED/COD/FAILED            | ''
			CANCELLED/BANK_TRANSFER/FAILED  | RECEIVE_PAYMENT
			CANCELLED/BANK_TRANSFER/SUCCEEDED | REFUND
			CANCELLED/BANK_TRANSFER/REFUNDED | ''
			""")
	void everythingElseIsRejected(String from, String allowed) {
		List<OrderAction> expected = allowed.isEmpty() ? List.of()
				: List.of(allowed.split(" ")).stream().map(OrderAction::valueOf).toList();

		assertThat(OrderFlow.allowedForAdmin(state(from))).containsExactlyElementsOf(expected);
		for (OrderAction action : OrderAction.values()) {
			if (!expected.contains(action)) {
				assertThat(OrderFlow.decide(state(from), action, OrderActor.ADMIN)).as(action.name()).isEqualTo(INVALID);
			}
		}
	}

	@Test
	void stockIsReturnedExactlyWhenEnteringCancelled() {
		for (OrderState s : everyState()) {
			for (OrderAction action : OrderAction.values()) {
				for (OrderActor actor : OrderActor.values()) {
					if (OrderFlow.decide(s, action, actor) instanceof Change c) {
						assertThat(c.returnStock()).as("%s %s %s", s, action, actor)
							.isEqualTo(s.status() != OrderStatus.CANCELLED && c.status() == OrderStatus.CANCELLED);
						if (s.status() == OrderStatus.CANCELLED || s.status() == OrderStatus.COMPLETED) {
							assertThat(c.status()).as("không có đường ra khỏi %s", s).isEqualTo(s.status());
						}
					}
				}
			}
		}
	}

	@Test
	void customerCancelsOnlyBeforeConfirmation() {
		assertThat(OrderFlow.decide(state("PENDING/COD/PENDING"), CANCEL, OrderActor.CUSTOMER))
			.isEqualTo(new Change(OrderStatus.CANCELLED, PaymentStatus.FAILED, OrderEvent.CANCELLED, true));
		assertThat(OrderFlow.decide(state("CANCELLED/COD/FAILED"), CANCEL, OrderActor.CUSTOMER)).as("bấm lại")
			.isEqualTo(new Nothing());
		for (String late : List.of("CONFIRMED/COD/PENDING", "CONFIRMED/BANK_TRANSFER/SUCCEEDED", "SHIPPING/COD/PENDING",
				"COMPLETED/COD/SUCCEEDED")) {
			assertThat(OrderFlow.decide(state(late), CANCEL, OrderActor.CUSTOMER)).as(late)
				.isEqualTo(new Rejected(RuleViolation.of(OrderErrorCode.ORDER_CANNOT_CANCEL)));
			assertThat(OrderFlow.customerCanCancel(state(late))).isFalse();
		}
		assertThat(OrderFlow.customerCanCancel(state("PENDING/BANK_TRANSFER/PENDING"))).isTrue();
		assertThat(OrderFlow.customerCanCancel(state("CANCELLED/COD/FAILED"))).isFalse();
	}

	@Test
	void customerAndSystemCanOnlyCancel() {
		for (OrderState s : everyState()) {
			for (OrderAction action : List.of(CONFIRM, SHIP, COMPLETE, RECEIVE_PAYMENT, REFUND)) {
				assertThat(OrderFlow.decide(s, action, OrderActor.CUSTOMER)).isInstanceOf(Rejected.class);
				assertThat(OrderFlow.decide(s, action, OrderActor.SYSTEM)).isEqualTo(new Nothing());
			}
		}
	}

	@Test
	void systemCancelsOnlyUnpaidTransfers() {
		for (OrderState s : everyState()) {
			boolean waiting = s.equals(state("PENDING/BANK_TRANSFER/PENDING"));
			assertThat(OrderFlow.decide(s, CANCEL, OrderActor.SYSTEM) instanceof Change).as(s.toString())
				.isEqualTo(waiting);
		}
	}

}
