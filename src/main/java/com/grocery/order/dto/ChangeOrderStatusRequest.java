package com.grocery.order.dto;

import com.grocery.common.text.Texts;
import com.grocery.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body {@code PUT /api/admin/orders/{id}/status}.
 *
 * @param reason  bắt buộc khi huỷ; khách không thấy
 * @param version {@code version} đã đọc, để phát hiện người khác vừa thao tác
 */
public record ChangeOrderStatusRequest(@NotNull OrderStatus status,
		@Size(max = 500) @Pattern(regexp = "[^\\p{Cntrl}\\p{Cs}]*") String reason, @NotNull Long version) {

	public ChangeOrderStatusRequest {
		reason = Texts.normalizeToNull(reason);
	}

}
