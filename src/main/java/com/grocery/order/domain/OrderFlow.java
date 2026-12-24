package com.grocery.order.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.order.OrderErrorCode;
import com.grocery.order.domain.OrderDecision.Change;
import com.grocery.order.domain.OrderDecision.Nothing;
import com.grocery.order.domain.OrderDecision.Rejected;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static com.grocery.order.domain.OrderStatus.CANCELLED;
import static com.grocery.order.domain.OrderStatus.COMPLETED;
import static com.grocery.order.domain.OrderStatus.CONFIRMED;
import static com.grocery.order.domain.OrderStatus.PENDING;
import static com.grocery.order.domain.OrderStatus.SHIPPING;

/**
 * Nơi duy nhất quyết định đơn chuyển trạng thái thế nào (sơ đồ ở docs/erd.md).
 * <p>
 * Hoàn tồn khi và chỉ khi đơn đi vào {@code CANCELLED}; không có đường ra khỏi đó nên không thể hoàn hai lần.
 */
public final class OrderFlow {

	private OrderFlow() {
	}

	public static OrderDecision decide(OrderState state, OrderAction action, OrderActor actor) {
		return switch (actor) {
			case ADMIN -> asAdmin(state, action).<OrderDecision>map(c -> c)
				.orElseGet(() -> rejected(OrderErrorCode.ORDER_INVALID_TRANSITION));
			case CUSTOMER -> asCustomer(state, action);
			case SYSTEM -> asSystem(state, action);
		};
	}

	/** Các thao tác quản trị viên làm được lúc này, để CMS không phải chép lại quy tắc. */
	public static List<OrderAction> allowedForAdmin(OrderState state) {
		return Arrays.stream(OrderAction.values()).filter(a -> asAdmin(state, a).isPresent()).toList();
	}

	public static boolean customerCanCancel(OrderState state) {
		return decide(state, OrderAction.CANCEL, OrderActor.CUSTOMER) instanceof Change;
	}

	private static Optional<Change> asAdmin(OrderState s, OrderAction action) {
		boolean transfer = s.method() == PaymentMethod.BANK_TRANSFER;
		return switch (action) {
			case CONFIRM -> when(s.status() == PENDING && !transfer,
					new Change(CONFIRMED, s.payment(), OrderEvent.CONFIRMED, false));
			case SHIP -> when(s.status() == CONFIRMED, new Change(SHIPPING, s.payment(), OrderEvent.SHIPPED, false));
			// Giao xong đơn COD nghĩa là đã thu tiền; đơn chuyển khoản tới bước này thì đã có tiền từ trước.
			case COMPLETE -> when(s.status() == SHIPPING,
					new Change(COMPLETED, PaymentStatus.SUCCEEDED, OrderEvent.COMPLETED, false));
			case CANCEL -> when(s.status() == PENDING || s.status() == CONFIRMED || s.status() == SHIPPING, cancel(s));
			case RECEIVE_PAYMENT -> receivePayment(s, transfer);
			case REFUND -> when(s.status() == CANCELLED && s.payment() == PaymentStatus.SUCCEEDED,
					new Change(CANCELLED, PaymentStatus.REFUNDED, OrderEvent.REFUNDED, false));
		};
	}

	/** Tiền tới sau khi đơn đã huỷ vẫn được ghi nhận để hoàn lại, nhưng đơn không sống lại: hàng có thể đã bán. */
	private static Optional<Change> receivePayment(OrderState s, boolean transfer) {
		if (!transfer) {
			return Optional.empty();
		}
		if (s.status() == PENDING && s.payment() == PaymentStatus.PENDING) {
			return Optional.of(new Change(CONFIRMED, PaymentStatus.SUCCEEDED, OrderEvent.PAYMENT_RECEIVED, false));
		}
		return when(s.status() == CANCELLED && s.payment() == PaymentStatus.FAILED,
				new Change(CANCELLED, PaymentStatus.SUCCEEDED, OrderEvent.PAYMENT_RECEIVED, false));
	}

	/** Khách chỉ huỷ được khi cửa hàng chưa xác nhận; huỷ lại đơn đã huỷ thì thôi. */
	private static OrderDecision asCustomer(OrderState s, OrderAction action) {
		if (action == OrderAction.CANCEL && s.status() == PENDING) {
			return cancel(s);
		}
		if (action == OrderAction.CANCEL && s.status() == CANCELLED) {
			return new Nothing();
		}
		return rejected(OrderErrorCode.ORDER_CANNOT_CANCEL);
	}

	/** Hệ thống chỉ huỷ đơn chuyển khoản chưa có tiền; đơn vừa đổi trạng thái thì bỏ qua. */
	private static OrderDecision asSystem(OrderState s, OrderAction action) {
		boolean waitingForTransfer = s.status() == PENDING && s.method() == PaymentMethod.BANK_TRANSFER
				&& s.payment() == PaymentStatus.PENDING;
		return action == OrderAction.CANCEL && waitingForTransfer ? cancel(s) : new Nothing();
	}

	private static Change cancel(OrderState s) {
		PaymentStatus payment = s.payment() == PaymentStatus.PENDING ? PaymentStatus.FAILED : s.payment();
		return new Change(CANCELLED, payment, OrderEvent.CANCELLED, true);
	}

	private static Optional<Change> when(boolean allowed, Change change) {
		return allowed ? Optional.of(change) : Optional.empty();
	}

	private static OrderDecision rejected(OrderErrorCode code) {
		return new Rejected(RuleViolation.of(code));
	}

}
