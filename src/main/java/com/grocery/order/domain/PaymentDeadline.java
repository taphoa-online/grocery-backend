package com.grocery.order.domain;

import java.time.Duration;
import java.time.Instant;

/** Hạn chuyển khoản: quá hạn mà chưa nhận tiền thì đơn tự huỷ để trả hàng về kho. */
public final class PaymentDeadline {

	static final Duration TRANSFER_WINDOW = Duration.ofHours(24);

	private PaymentDeadline() {
	}

	/** {@code null} với COD. */
	public static Instant of(Instant now, PaymentMethod method) {
		return method == PaymentMethod.BANK_TRANSFER ? now.plus(TRANSFER_WINDOW) : null;
	}

	/** Đúng bằng hạn là đã quá hạn. */
	public static boolean isOverdue(Instant dueAt, Instant now) {
		return dueAt != null && !now.isBefore(dueAt);
	}

}
