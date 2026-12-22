package com.grocery.common.error;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Một lỗi theo trường trong phản hồi {@code VALIDATION_FAILED} (data-model.md §3).
 *
 * @param field   đường dẫn trường theo request, vd. {@code items[0].quantity}
 * @param reason  mã lý do ổn định, vd. {@code REQUIRED}, {@code TOO_LONG}
 * @param params  tham số liên quan, vd. {@code {"max": 255}}; không bao giờ null
 * @param message thông điệp tiếng Việt đã điền tham số
 */
public record FieldErrorItem(String field, String reason, Map<String, Object> params, String message) {

	public FieldErrorItem {
		params = (params == null || params.isEmpty())
				? Map.of()
				: Collections.unmodifiableMap(new LinkedHashMap<>(params));
	}

	public FieldErrorItem withMessage(String newMessage) {
		return new FieldErrorItem(field, reason, params, newMessage);
	}

}
