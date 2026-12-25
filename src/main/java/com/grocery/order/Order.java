package com.grocery.order;

import com.grocery.order.domain.OrderRow;
import com.grocery.order.domain.OrderStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** Bảng {@code orders}. Tên entity khác tên lớp vì {@code Order} là từ khoá trong câu truy vấn. */
@Entity(name = "CustomerOrder")
@Table(name = "orders")
class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String code;

	@Enumerated(EnumType.STRING)
	private OrderStatus status;

	private String recipientName;

	private String phone;

	private String addressLine;

	private String ward;

	private String province;

	private String note;

	private long subtotal;

	private long discountTotal;

	private long shippingFee;

	private long grandTotal;

	private Instant paymentDueAt;

	private UUID idempotencyKey;

	private String searchText;

	@Version
	private long version;

	private Instant createdAt;

	private Instant updatedAt;

	protected Order() {
	}

	/** Người nhận, đã chuẩn hoá. */
	record Recipient(String name, String phone, String addressLine, String ward, String province, String note) {
	}

	/** Tiền của đơn, đơn vị đồng. */
	record Money(long subtotal, long discountTotal, long shippingFee, long grandTotal) {
	}

	Order(String code, Recipient recipient, Money money, Instant paymentDueAt, UUID idempotencyKey, String searchText,
			Instant now) {
		this.code = code;
		this.status = OrderStatus.PENDING;
		this.recipientName = recipient.name();
		this.phone = recipient.phone();
		this.addressLine = recipient.addressLine();
		this.ward = recipient.ward();
		this.province = recipient.province();
		this.note = recipient.note();
		this.subtotal = money.subtotal();
		this.discountTotal = money.discountTotal();
		this.shippingFee = money.shippingFee();
		this.grandTotal = money.grandTotal();
		this.paymentDueAt = paymentDueAt;
		this.idempotencyKey = idempotencyKey;
		this.searchText = searchText;
		this.createdAt = now;
		this.updatedAt = now;
	}

	Long getId() {
		return id;
	}

	OrderStatus getStatus() {
		return status;
	}

	Instant getPaymentDueAt() {
		return paymentDueAt;
	}

	void changeStatus(OrderStatus status, Instant now) {
		this.status = status;
		this.updatedAt = now;
	}

	String getPhone() {
		return phone;
	}

	OrderRow toRow() {
		return new OrderRow(id, code, status, recipientName, phone, addressLine, ward, province, note, subtotal,
				discountTotal, shippingFee, grandTotal, paymentDueAt, version, createdAt, updatedAt);
	}

}
