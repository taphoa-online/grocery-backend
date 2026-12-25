package com.grocery.order.domain;

import com.grocery.common.error.ConstraintReasonMapper;
import com.grocery.common.error.FieldErrorItem;
import com.grocery.common.error.RuleViolation;
import com.grocery.order.OrderErrorCode;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.grocery.order.OrderErrorCode.ORDER_CART_EMPTY;
import static com.grocery.order.OrderErrorCode.ORDER_CART_NOT_READY;
import static com.grocery.order.OrderErrorCode.ORDER_IDEMPOTENCY_CONFLICT;
import static com.grocery.order.OrderErrorCode.ORDER_OPEN_LIMIT_REACHED;
import static com.grocery.order.OrderErrorCode.ORDER_PAYMENT_METHOD_UNAVAILABLE;
import static com.grocery.order.OrderErrorCode.ORDER_QUOTE_CHANGED;
import static com.grocery.order.OrderErrorCode.ORDER_VERSION_CONFLICT;

/** Quy tắc đặt hàng. Quy tắc chuyển trạng thái nằm ở {@link OrderFlow}. */
public final class OrderRules {

	/** Số đơn chờ xác nhận tối đa của một số điện thoại, để đơn ảo không giữ hết hàng. */
	public static final int MAX_OPEN_ORDERS = 3;

	private OrderRules() {
	}

	/** Khoá gửi lại chỉ mở được đơn của chính số điện thoại đó: khoá bị lộ cũng không xem được đơn người khác. */
	public static Optional<RuleViolation> checkReplay(String phoneOfOrder, String phone) {
		return violationIf(!phoneOfOrder.equals(phone), ORDER_IDEMPOTENCY_CONFLICT);
	}

	/** Giỏ có đặt được không: giỏ rỗng → có món chưa mua được. Kiểm trước khi tính tiền. */
	public static Optional<RuleViolation> checkCart(int itemCount, boolean readyToCheckout) {
		return violationIf(itemCount == 0, ORDER_CART_EMPTY)
			.or(() -> violationIf(!readyToCheckout, ORDER_CART_NOT_READY));
	}

	/**
	 * Thứ tự theo hợp đồng: bảng giá đã đổi → cách trả tiền → số đơn đang chờ.
	 *
	 * @param quoteId    bảng giá khách đã xem
	 * @param openOrders số đơn chờ xác nhận hiện có của số điện thoại này
	 */
	public static Optional<RuleViolation> checkPlace(String quoteId, Quote current, PaymentMethod method,
			List<PaymentMethod> available, long openOrders) {
		return violationIf(!current.id().equals(quoteId), ORDER_QUOTE_CHANGED)
			.or(() -> violationIf(!available.contains(method), ORDER_PAYMENT_METHOD_UNAVAILABLE))
			.or(() -> openOrders < MAX_OPEN_ORDERS ? Optional.empty()
					: Optional.of(new RuleViolation(ORDER_OPEN_LIMIT_REACHED, Map.of("max", MAX_OPEN_ORDERS))));
	}

	/** Chưa cấu hình tài khoản ngân hàng thì chỉ còn COD. */
	public static List<PaymentMethod> availableMethods(boolean bankConfigured) {
		return bankConfigured ? List.of(PaymentMethod.COD, PaymentMethod.BANK_TRANSFER) : List.of(PaymentMethod.COD);
	}

	/** Huỷ đơn của khách thì phải ghi lý do; các bước khác không bắt buộc. */
	public static List<FieldErrorItem> checkReason(OrderStatus target, String reason) {
		return target == OrderStatus.CANCELLED && reason == null
				? List.of(new FieldErrorItem("reason", ConstraintReasonMapper.REQUIRED, Map.of(), null)) : List.of();
	}

	public static Optional<RuleViolation> checkVersion(long expected, long actual) {
		return violationIf(expected != actual, ORDER_VERSION_CONFLICT);
	}

	private static Optional<RuleViolation> violationIf(boolean condition, OrderErrorCode code) {
		return condition ? Optional.of(RuleViolation.of(code)) : Optional.empty();
	}

}
