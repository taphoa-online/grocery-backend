package com.grocery.common.error;

import java.time.Instant;
import java.util.List;

/**
 * Body chung của mọi phản hồi lỗi — RFC 9457 Problem Details + trường mở rộng
 * (data-model.md §2, contracts/error-response.md).
 */
public record ApiError(
		String type,
		String title,
		int status,
		String detail,
		String instance,
		String code,
		String traceId,
		Instant timestamp,
		List<FieldErrorItem> errors) {

	public ApiError {
		errors = errors == null ? List.of() : List.copyOf(errors);
	}

}
