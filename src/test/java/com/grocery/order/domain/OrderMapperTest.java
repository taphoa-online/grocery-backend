package com.grocery.order.domain;

import com.grocery.order.dto.AdminOrderResponse;
import com.grocery.order.dto.OrderResponse;
import com.grocery.product.domain.SellableProduct;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.grocery.order.domain.PaymentMethod.BANK_TRANSFER;
import static com.grocery.order.domain.PaymentMethod.COD;
import static org.assertj.core.api.Assertions.assertThat;

class OrderMapperTest {

	private static final Instant CREATED = Instant.parse("2026-12-24T08:00:00Z");

	private static final Instant DUE = Instant.parse("2026-12-25T08:00:00Z");

	private static final BankAccount BANK = new BankAccount("970416", "ACB", "257678859", "NGUYEN VAN A");

	private static final List<OrderItemRow> ITEMS = List.of(
			new OrderItemRow(1, "Coca (tên cũ)", "SP1", "lon", 10_000, 2, 20_000),
			new OrderItemRow(2, "Muối", "SP2", "gói", 5_000, 1, 5_000));

	private static final Map<Long, SellableProduct> PRODUCTS = Map.of(1L,
			new SellableProduct(1, "coca", "Coca (tên mới)", "SP1", "lon", "/api/images/a.jpg", 99_000, true, 5), 2L,
			new SellableProduct(2, "muoi", "Muối", "SP2", "gói", null, 5_000, false, 0));

	private static final List<HistoryRow> HISTORY = List.of(
			new HistoryRow(OrderEvent.PLACED, null, OrderStatus.PENDING, PaymentStatus.PENDING, OrderActor.CUSTOMER,
					null, null, CREATED),
			new HistoryRow(OrderEvent.CANCELLED, OrderStatus.PENDING, OrderStatus.CANCELLED, PaymentStatus.FAILED,
					OrderActor.ADMIN, 7L, "Khách không nghe máy", DUE));

	private static OrderRow order(OrderStatus status) {
		return new OrderRow(5, "DH7K2M9QXW", status, "Nguyễn Văn A", "0901234567", "12 Lê Lợi", "Phường Bến Thành",
				"TP. Hồ Chí Minh", null, 25_000, 0, 20_000, 45_000, DUE, 3, CREATED, DUE);
	}

	private static PaymentRow payment(PaymentMethod method, PaymentStatus status) {
		return new PaymentRow(method, status, 45_000, "FT1", null, null);
	}

	private static OrderResponse toPublic(OrderStatus status, PaymentMethod method, PaymentStatus payment) {
		return OrderMapper.toPublic(order(status), ITEMS, payment(method, payment), HISTORY, PRODUCTS,
				Optional.of(BANK));
	}

	private static AdminOrderResponse toAdmin(OrderStatus status, PaymentMethod method, PaymentStatus payment) {
		return OrderMapper.toAdmin(order(status), ITEMS, payment(method, payment), HISTORY, PRODUCTS,
				Map.of(7L, "Chị Lan"));
	}

	@Test
	void keepsNameAndPriceFromOrderTime() {
		OrderResponse r = toPublic(OrderStatus.PENDING, COD, PaymentStatus.PENDING);

		assertThat(r.items()).containsExactly(
				new OrderResponse.Item("coca", "Coca (tên cũ)", "lon", "/api/images/a.jpg", 10_000, 2, 20_000),
				new OrderResponse.Item(null, "Muối", "gói", null, 5_000, 1, 5_000));
		assertThat(r.subtotal()).isEqualTo(25_000);
		assertThat(r.shippingFee()).isEqualTo(20_000);
		assertThat(r.grandTotal()).isEqualTo(45_000);
		assertThat(r.note()).isNull();
		assertThat(r.canCancel()).isTrue();
	}

	@Test
	void productMissingFromCatalogueStillShows() {
		OrderResponse r = OrderMapper.toPublic(order(OrderStatus.PENDING), ITEMS, payment(COD, PaymentStatus.PENDING),
				List.of(), Map.of(), Optional.empty());

		assertThat(r.items()).extracting(OrderResponse.Item::name).containsExactly("Coca (tên cũ)", "Muối");
		assertThat(r.items()).extracting(OrderResponse.Item::imageUrl).containsOnlyNulls();
	}

	@Test
	void bankTransferIsShownOnlyWhileWaitingForMoney() {
		OrderResponse.BankTransfer transfer = toPublic(OrderStatus.PENDING, BANK_TRANSFER, PaymentStatus.PENDING)
			.bankTransfer();
		assertThat(transfer.accountNumber()).isEqualTo("257678859");
		assertThat(transfer.amount()).isEqualTo(45_000);
		assertThat(transfer.content()).isEqualTo("DH7K2M9QXW");
		assertThat(transfer.qrPayload()).contains("540545000", "DH7K2M9QXW");
		assertThat(transfer.dueAt()).isEqualTo(DUE);

		assertThat(toPublic(OrderStatus.PENDING, COD, PaymentStatus.PENDING).bankTransfer()).isNull();
		assertThat(toPublic(OrderStatus.CONFIRMED, BANK_TRANSFER, PaymentStatus.SUCCEEDED).bankTransfer()).isNull();
		assertThat(toPublic(OrderStatus.CANCELLED, BANK_TRANSFER, PaymentStatus.FAILED).bankTransfer())
			.as("không mời chuyển tiền cho đơn đã huỷ")
			.isNull();
	}

	@Test
	void bankAccountRemovedFromConfigurationIsNotAnError() {
		assertThat(OrderMapper
			.toPublic(order(OrderStatus.PENDING), ITEMS, payment(BANK_TRANSFER, PaymentStatus.PENDING), HISTORY,
					PRODUCTS, Optional.empty())
			.bankTransfer()).isNull();
	}

	@Test
	void adminSeesWhoDidWhatAndWhy() {
		AdminOrderResponse r = toAdmin(OrderStatus.CANCELLED, COD, PaymentStatus.FAILED);

		assertThat(r.history().getFirst().adminName()).isNull();
		assertThat(r.history().getLast().adminName()).isEqualTo("Chị Lan");
		assertThat(r.history().getLast().reason()).isEqualTo("Khách không nghe máy");
		assertThat(r.items().getFirst().sku()).isEqualTo("SP1");
		assertThat(r.version()).isEqualTo(3);
		assertThat(r.payment().dueAt()).isEqualTo(DUE);
	}

	@Test
	void allowedActionsFollowOrderFlow() {
		assertThat(toAdmin(OrderStatus.PENDING, COD, PaymentStatus.PENDING).allowedActions())
			.containsExactly(OrderAction.CONFIRM, OrderAction.CANCEL);
		assertThat(toAdmin(OrderStatus.COMPLETED, COD, PaymentStatus.SUCCEEDED).allowedActions()).isEmpty();
	}

	@Test
	void needsRefundOnlyWhenCancelledOrderStillHoldsMoney() {
		assertThat(toAdmin(OrderStatus.CANCELLED, BANK_TRANSFER, PaymentStatus.SUCCEEDED).needsRefund()).isTrue();
		assertThat(toAdmin(OrderStatus.CANCELLED, BANK_TRANSFER, PaymentStatus.REFUNDED).needsRefund()).isFalse();
		assertThat(toAdmin(OrderStatus.COMPLETED, COD, PaymentStatus.SUCCEEDED).needsRefund()).isFalse();
		assertThat(OrderMapper
			.toAdminItem(order(OrderStatus.CANCELLED), payment(BANK_TRANSFER, PaymentStatus.SUCCEEDED))
			.needsRefund()).isTrue();
	}

	/** Thêm trường mới vào bản cho khách phải là quyết định có chủ đích: không lộ id, SKU, lý do, quản trị viên. */
	@Test
	void publicOrderExposesOnlyAgreedFields() {
		assertThat(names(OrderResponse.class)).containsExactlyInAnyOrder("code", "status", "paymentMethod",
				"paymentStatus", "canCancel", "recipientName", "phone", "addressLine", "ward", "province", "note",
				"items", "subtotal", "discountTotal", "shippingFee", "grandTotal", "bankTransfer", "history",
				"createdAt");
		assertThat(names(OrderResponse.Item.class)).containsExactlyInAnyOrder("slug", "name", "unit", "imageUrl",
				"unitPrice", "quantity", "lineTotal");
		assertThat(names(OrderResponse.Event.class)).containsExactlyInAnyOrder("event", "at");
	}

	private static List<String> names(Class<?> type) {
		return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
	}

}
