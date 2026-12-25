package com.grocery.order;

import com.grocery.common.error.BusinessException;
import com.grocery.common.error.RuleViolation;
import com.grocery.order.domain.OrderAction;
import com.grocery.order.domain.OrderActor;
import com.grocery.order.domain.OrderDecision.Change;
import com.grocery.order.domain.OrderDecision.Nothing;
import com.grocery.order.domain.OrderDecision.Rejected;
import com.grocery.order.domain.OrderFlow;
import com.grocery.order.domain.OrderItemRow;
import com.grocery.order.domain.OrderState;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentRow;
import com.grocery.product.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Nơi duy nhất ghi thay đổi trạng thái đơn, dùng chung cho khách, quản trị viên và job. Quyết định do {@link OrderFlow}.
 */
@Component
class OrderTransitions {

	private static final Logger log = LoggerFactory.getLogger(OrderTransitions.class);

	private final OrderItemRepository items;

	private final PaymentRepository payments;

	private final OrderStatusHistoryRepository history;

	private final ProductService products;

	private final Clock clock;

	OrderTransitions(OrderItemRepository items, PaymentRepository payments, OrderStatusHistoryRepository history,
			ProductService products, Clock clock) {
		this.items = items;
		this.payments = payments;
		this.history = history;
		this.products = products;
		this.clock = clock;
	}

	/** Ai thao tác. {@code adminId} có khi và chỉ khi là quản trị viên. */
	record By(OrderActor actor, Long adminId) {

		static By customer() {
			return new By(OrderActor.CUSTOMER, null);
		}

		static By system() {
			return new By(OrderActor.SYSTEM, null);
		}

		static By admin(long adminId) {
			return new By(OrderActor.ADMIN, adminId);
		}

	}

	/**
	 * Quyết định → ghi đơn, thanh toán, lịch sử → hoàn tồn nếu cần.
	 *
	 * @param order  đã khoá bằng {@code OrderRepository.findForUpdate} trong transaction này
	 * @param reason ghi vào lịch sử, chỉ cửa hàng thấy; có thể {@code null}
	 * @return {@code false} khi không có gì phải làm
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean apply(Order order, OrderAction action, By by, String reason) {
		long id = order.getId();
		Payment payment = payments.findByOrderId(id).orElseThrow();
		OrderStatus before = order.getStatus();
		PaymentRow paid = payment.toRow();
		return switch (OrderFlow.decide(new OrderState(before, paid.method(), paid.status()), action, by.actor())) {
			case Rejected(RuleViolation violation) -> throw new BusinessException(violation.code(), violation.params());
			case Nothing() -> false;
			case Change change -> {
				Instant now = clock.instant();
				order.changeStatus(change.status(), now);
				payment.changeStatus(change.payment(), now);
				history.save(new OrderStatusHistory(id, change.event(), before, change.status(), change.payment(),
						by.actor(), by.adminId(), reason, now));
				if (change.returnStock()) {
					products.giveBackStock(items.findByOrderIdOrderById(id)
						.stream()
						.map(OrderItem::toRow)
						.collect(Collectors.toMap(OrderItemRow::productId, OrderItemRow::quantity)));
				}
				log.info("order.changed orderId={} event={} status={}->{} payment={}->{} actor={} adminId={}", id,
						change.event(), before, change.status(), paid.status(), change.payment(), by.actor(),
						by.adminId());
				yield true;
			}
		};
	}

}
