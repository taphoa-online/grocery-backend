package com.grocery.order;

import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentRow;
import com.grocery.order.domain.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

/** Bảng {@code payment}: tách khỏi đơn để sau này một đơn có nhiều lần thanh toán. */
@Entity
class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private PaymentMethod method;

	@Enumerated(EnumType.STRING)
	private PaymentStatus status;

	private long amount;

	/** Mã giao dịch ngân hàng quản trị viên ghi lại. */
	private String reference;

	private Instant paidAt;

	private Instant refundedAt;

	private Instant createdAt;

	private Instant updatedAt;

	protected Payment() {
	}

	Payment(long orderId, PaymentMethod method, long amount, Instant now) {
		this.orderId = orderId;
		this.method = method;
		this.status = PaymentStatus.PENDING;
		this.amount = amount;
		this.createdAt = now;
		this.updatedAt = now;
	}

	Long getOrderId() {
		return orderId;
	}

	void changeStatus(PaymentStatus status, Instant now) {
		this.status = status;
		this.updatedAt = now;
	}

	PaymentRow toRow() {
		return new PaymentRow(method, status, amount, reference, paidAt, refundedAt);
	}

}
