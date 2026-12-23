package com.grocery.common.error;

import java.util.Map;

/**
 * Header HTTP đi kèm phản hồi lỗi nghiệp vụ, dựng từ tham số của {@link BusinessException} (hàm pure).
 * <p>
 * Hiện có: tham số {@link #RETRY_AFTER_SECONDS} (số nguyên dương) → header {@code Retry-After} — vd. khi tạm
 * khoá đăng nhập. Tham số này chỉ dùng cho header, không xuất hiện trong body.
 */
public final class ErrorHeaders {

	public static final String RETRY_AFTER_SECONDS = "retryAfterSeconds";

	public static final String RETRY_AFTER = "Retry-After";

	private ErrorHeaders() {
	}

	public static Map<String, String> from(Map<String, ?> params) {
		if (params == null) {
			return Map.of();
		}
		if (params.get(RETRY_AFTER_SECONDS) instanceof Number seconds && seconds.longValue() > 0) {
			return Map.of(RETRY_AFTER, Long.toString(seconds.longValue()));
		}
		return Map.of();
	}

}
