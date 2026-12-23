package com.grocery.common.error;

import java.util.Map;

/** Kết quả "vi phạm quy tắc" của hàm pure: mã lỗi và tham số điền vào thông điệp (vd. {@code max}). */
public record RuleViolation(ErrorCodeSpec code, Map<String, Object> params) {

	public RuleViolation {
		params = params == null ? Map.of() : Map.copyOf(params);
	}

	public static RuleViolation of(ErrorCodeSpec code) {
		return new RuleViolation(code, Map.of());
	}

}
