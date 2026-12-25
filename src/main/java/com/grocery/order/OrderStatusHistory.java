package com.grocery.order;

import com.grocery.order.domain.HistoryRow;
import com.grocery.order.domain.OrderActor;
import com.grocery.order.domain.OrderEvent;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** Bảng {@code order_status_history}: chỉ thêm, không sửa, không xoá. */
@Entity
@Immutable
class OrderStatusHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private OrderEvent event;

	/** {@code null} khi vừa đặt. */
	@Enumerated(EnumType.STRING)
	private OrderStatus fromStatus;

	@Enumerated(EnumType.STRING)
	private OrderStatus toStatus;

	@Enumerated(EnumType.STRING)
	private PaymentStatus paymentStatus;

	@Enumerated(EnumType.STRING)
	private OrderActor actor;

	/** Có khi và chỉ khi {@code actor} là {@code ADMIN}. */
	private Long adminId;

	private String reason;

	private Instant createdAt;

	protected OrderStatusHistory() {
	}

	OrderStatusHistory(long orderId, OrderEvent event, OrderStatus fromStatus, OrderStatus toStatus,
			PaymentStatus paymentStatus, OrderActor actor, Long adminId, String reason, Instant now) {
		this.orderId = orderId;
		this.event = event;
		this.fromStatus = fromStatus;
		this.toStatus = toStatus;
		this.paymentStatus = paymentStatus;
		this.actor = actor;
		this.adminId = adminId;
		this.reason = reason;
		this.createdAt = now;
	}

	HistoryRow toRow() {
		return new HistoryRow(event, fromStatus, toStatus, paymentStatus, actor, adminId, reason, createdAt);
	}

}
