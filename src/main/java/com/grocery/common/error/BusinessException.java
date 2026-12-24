package com.grocery.common.error;

import java.util.List;
import java.util.Map;

/**
 * Lỗi nghiệp vụ có mã ổn định (FR-012). Ném từ service; {@code GlobalExceptionHandler} tự trả về
 * theo định dạng lỗi chung với status và thông điệp lấy từ {@link ErrorCodeSpec}.
 */
public class BusinessException extends RuntimeException {

	private final transient ErrorCodeSpec errorCode;

	private final transient Map<String, Object> params;

	private final transient List<FieldErrorItem> fieldErrors;

	public BusinessException(ErrorCodeSpec errorCode) {
		this(errorCode, Map.of());
	}

	public BusinessException(ErrorCodeSpec errorCode, Map<String, Object> params) {
		this(errorCode, params, List.of());
	}

	/** @param fieldErrors lỗi theo trường trả ở {@code errors[]}; {@code message} được điền sau, để {@code null} */
	public BusinessException(ErrorCodeSpec errorCode, Map<String, Object> params, List<FieldErrorItem> fieldErrors) {
		super(errorCode.name());
		this.errorCode = errorCode;
		this.params = params == null ? Map.of() : Map.copyOf(params);
		this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
	}

	public ErrorCodeSpec errorCode() {
		return errorCode;
	}

	/** Tham số để điền vào thông điệp, vd. {@code {"productName": "Mì gói"}}. */
	public Map<String, Object> params() {
		return params;
	}

	/** Rỗng với hầu hết lỗi nghiệp vụ. */
	public List<FieldErrorItem> fieldErrors() {
		return fieldErrors;
	}

}
