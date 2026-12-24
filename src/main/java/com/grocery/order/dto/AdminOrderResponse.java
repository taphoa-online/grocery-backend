package com.grocery.order.dto;

import com.grocery.order.domain.OrderAction;
import com.grocery.order.domain.OrderActor;
import com.grocery.order.domain.OrderEvent;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentStatus;

import java.time.Instant;
import java.util.List;

/**
 * Đơn hàng đầy đủ cho CMS.
 *
 * @param needsRefund    đơn đã huỷ nhưng đang giữ tiền của khách
 * @param allowedActions thao tác làm được lúc này
 */
public record AdminOrderResponse(long id, String code, OrderStatus status, boolean needsRefund,
		List<OrderAction> allowedActions, String recipientName, String phone, String addressLine, String ward,
		String province, String note, List<Item> items, long subtotal, long discountTotal, long shippingFee,
		long grandTotal, Payment payment, List<Event> history, long version, Instant createdAt, Instant updatedAt) {

	public record Item(long productId, String name, String sku, String unit, String imageUrl, long unitPrice,
			int quantity, long lineTotal) {
	}

	public record Payment(PaymentMethod method, PaymentStatus status, long amount, String reference, Instant dueAt,
			Instant paidAt, Instant refundedAt) {
	}

	/** @param adminName chỉ có khi {@code actor} là {@code ADMIN} */
	public record Event(OrderEvent event, OrderStatus fromStatus, OrderStatus toStatus, PaymentStatus paymentStatus,
			OrderActor actor, String adminName, String reason, Instant at) {
	}

}
