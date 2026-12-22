package com.grocery.common.error;

import java.util.Map;

/**
 * Lỗi nghiệp vụ có mã ổn định (FR-012). Ném từ service; {@code GlobalExceptionHandler} tự trả về
 * theo định dạng lỗi chung với status và thông điệp lấy từ {@link ErrorCodeSpec}.
 */
public class BusinessException extends RuntimeException {

	private final transient ErrorCodeSpec errorCode;

	private final transient Map<String, Object> params;

	public BusinessException(ErrorCodeSpec errorCode) {
		this(errorCode, Map.of());
	}

	public BusinessException(ErrorCodeSpec errorCode, Map<String, Object> params) {
		super(errorCode.name());
		this.errorCode = errorCode;
		this.params = params == null ? Map.of() : Map.copyOf(params);
	}

	public ErrorCodeSpec errorCode() {
		return errorCode;
	}

	/** Tham số để điền vào thông điệp, vd. {@code {"productName": "Mì gói"}}. */
	public Map<String, Object> params() {
		return params;
	}

}
