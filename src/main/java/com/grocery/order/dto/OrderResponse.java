package com.grocery.order.dto;

import com.grocery.order.domain.OrderEvent;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentStatus;

import java.time.Instant;
import java.util.List;

/**
 * Đơn hàng trả cho khách. Không có id, SKU, lý do hay tên quản trị viên.
 *
 * @param bankTransfer thông tin chuyển khoản, chỉ có khi đơn còn chờ tiền
 */
public record OrderResponse(String code, OrderStatus status, PaymentMethod paymentMethod, PaymentStatus paymentStatus,
		boolean canCancel, String recipientName, String phone, String addressLine, String ward, String province,
		String note, List<Item> items, long subtotal, long discountTotal, long shippingFee, long grandTotal,
		BankTransfer bankTransfer, List<Event> history, Instant createdAt) {

	/** Tên, giá là của lúc đặt; {@code slug}, {@code imageUrl} là hiện tại, {@code null} khi không còn. */
	public record Item(String slug, String name, String unit, String imageUrl, long unitPrice, int quantity,
			long lineTotal) {
	}

	/** @param qrPayload chuỗi VietQR để vẽ thành hình */
	public record BankTransfer(String bankName, String accountNumber, String accountName, long amount, String content,
			String qrPayload, Instant dueAt) {
	}

	public record Event(OrderEvent event, Instant at) {
	}

}
