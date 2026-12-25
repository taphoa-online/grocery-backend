package com.grocery.order.dto;

import com.grocery.common.text.Texts;
import com.grocery.order.domain.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body {@code PUT /api/admin/orders/{id}/payment}.
 *
 * @param reference mã giao dịch ngân hàng của lần nhận hoặc hoàn tiền này, không bắt buộc
 * @param version   {@code version} đã đọc, để phát hiện người khác vừa thao tác
 */
public record ChangePaymentRequest(@NotNull PaymentStatus status,
		@Size(max = 100) @Pattern(regexp = "[^\\p{Cntrl}\\p{Cs}]*") String reference, @NotNull Long version) {

	public ChangePaymentRequest {
		reference = Texts.normalizeToNull(reference);
	}

}
