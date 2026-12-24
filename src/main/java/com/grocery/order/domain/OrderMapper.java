package com.grocery.order.domain;

import com.grocery.order.dto.AdminOrderListItem;
import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.OrderResponse;
import com.grocery.order.dto.OrderResponse.BankTransfer;
import com.grocery.product.domain.SellableProduct;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Dựng đơn hàng trả về. Bản cho khách không bao giờ chứa id, SKU, lý do hay quản trị viên nào thao tác. */
public final class OrderMapper {

	private OrderMapper() {
	}

	/**
	 * @param products sản phẩm hiện tại theo id, chỉ để lấy ảnh và đường dẫn
	 * @param bank     rỗng khi cửa hàng chưa cấu hình tài khoản
	 */
	public static OrderResponse toPublic(OrderRow o, List<OrderItemRow> items, PaymentRow payment,
			List<HistoryRow> history, Map<Long, SellableProduct> products, Optional<BankAccount> bank) {
		return new OrderResponse(o.code(), o.status(), payment.method(), payment.status(),
				OrderFlow.customerCanCancel(state(o, payment)), o.recipientName(), o.phone(), o.addressLine(), o.ward(),
				o.province(), o.note(), items.stream().map(i -> toPublicItem(i, products.get(i.productId()))).toList(),
				o.subtotal(), o.discountTotal(), o.shippingFee(), o.grandTotal(),
				bank.filter(b -> waitsForTransfer(o, payment)).map(b -> toBankTransfer(o, payment, b)).orElse(null),
				history.stream().map(h -> new OrderResponse.Event(h.event(), h.createdAt())).toList(), o.createdAt());
	}

	public static AdminOrderListItem toAdminItem(OrderRow o, PaymentRow payment) {
		return new AdminOrderListItem(o.id(), o.code(), o.status(), payment.method(), payment.status(),
				needsRefund(o, payment), o.recipientName(), o.phone(), o.grandTotal(), o.paymentDueAt(), o.createdAt());
	}

	/** @param adminNames tên quản trị viên theo id */
	public static AdminOrderResponse toAdmin(OrderRow o, List<OrderItemRow> items, PaymentRow payment,
			List<HistoryRow> history, Map<Long, SellableProduct> products, Map<Long, String> adminNames) {
		return new AdminOrderResponse(o.id(), o.code(), o.status(), needsRefund(o, payment),
				OrderFlow.allowedForAdmin(state(o, payment)), o.recipientName(), o.phone(), o.addressLine(), o.ward(),
				o.province(), o.note(), items.stream().map(i -> toAdminItem(i, products.get(i.productId()))).toList(),
				o.subtotal(), o.discountTotal(), o.shippingFee(), o.grandTotal(),
				new AdminOrderResponse.Payment(payment.method(), payment.status(), payment.amount(),
						payment.reference(), o.paymentDueAt(), payment.paidAt(), payment.refundedAt()),
				history.stream().map(h -> toAdminEvent(h, adminNames)).toList(), o.version(), o.createdAt(),
				o.updatedAt());
	}

	private static OrderState state(OrderRow o, PaymentRow payment) {
		return new OrderState(o.status(), payment.method(), payment.status());
	}

	private static boolean needsRefund(OrderRow o, PaymentRow payment) {
		return o.status() == OrderStatus.CANCELLED && payment.status() == PaymentStatus.SUCCEEDED;
	}

	private static boolean waitsForTransfer(OrderRow o, PaymentRow payment) {
		return o.status() == OrderStatus.PENDING && payment.method() == PaymentMethod.BANK_TRANSFER
				&& payment.status() == PaymentStatus.PENDING;
	}

	private static BankTransfer toBankTransfer(OrderRow o, PaymentRow payment, BankAccount bank) {
		return new BankTransfer(bank.bankName(), bank.number(), bank.holder(), payment.amount(), o.code(),
				VietQr.payload(bank, payment.amount(), o.code()), o.paymentDueAt());
	}

	/** Sản phẩm đang ẩn thì không có đường dẫn: trang sản phẩm không mở được. */
	private static OrderResponse.Item toPublicItem(OrderItemRow i, SellableProduct current) {
		return new OrderResponse.Item(current == null || !current.visible() ? null : current.slug(), i.name(), i.unit(),
				imageUrl(current), i.unitPrice(), i.quantity(), i.lineTotal());
	}

	private static AdminOrderResponse.Item toAdminItem(OrderItemRow i, SellableProduct current) {
		return new AdminOrderResponse.Item(i.productId(), i.name(), i.sku(), i.unit(), imageUrl(current), i.unitPrice(),
				i.quantity(), i.lineTotal());
	}

	private static AdminOrderResponse.Event toAdminEvent(HistoryRow h, Map<Long, String> adminNames) {
		return new AdminOrderResponse.Event(h.event(), h.fromStatus(), h.toStatus(), h.paymentStatus(), h.actor(),
				h.adminId() == null ? null : adminNames.get(h.adminId()), h.reason(), h.createdAt());
	}

	private static String imageUrl(SellableProduct current) {
		return current == null ? null : current.imageUrl();
	}

}
