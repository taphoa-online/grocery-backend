package com.grocery.order.domain;

import com.grocery.common.error.RuleViolation;

/** Kết quả {@link OrderFlow#decide}. */
public sealed interface OrderDecision {

	/**
	 * Được phép: ghi trạng thái mới và một dòng lịch sử.
	 *
	 * @param returnStock phải hoàn tồn kho của cả đơn
	 */
	record Change(OrderStatus status, PaymentStatus payment, OrderEvent event, boolean returnStock)
			implements OrderDecision {
	}

	/** Không có gì phải làm và không phải lỗi, vd. khách bấm huỷ lần thứ hai. */
	record Nothing() implements OrderDecision {
	}

	record Rejected(RuleViolation violation) implements OrderDecision {
	}

}
