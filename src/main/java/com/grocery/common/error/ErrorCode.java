package com.grocery.common.error;

/**
 * Bộ mã lỗi chung của hệ thống (FR-011, data-model.md §1).
 * Thông điệp tiếng Việt nằm ở {@code messages.properties} với khoá {@code error.<MÃ>}.
 */
public enum ErrorCode implements ErrorCodeSpec {

	VALIDATION_FAILED(400),
	MALFORMED_REQUEST(400),
	NOT_FOUND(404),
	METHOD_NOT_ALLOWED(405),
	PAYLOAD_TOO_LARGE(413),
	UNSUPPORTED_MEDIA_TYPE(415),
	INTERNAL_ERROR(500);

	private final int httpStatus;

	ErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

	/**
	 * Chọn mã lỗi chung cho một lỗi hạ tầng chỉ biết mã HTTP (lỗi do Spring MVC sinh ra).
	 * 400 → VALIDATION_FAILED, 404, 405, 413, 415 → mã tương ứng, 5xx → INTERNAL_ERROR,
	 * các 4xx khác → MALFORMED_REQUEST.
	 */
	public static ErrorCode forHttpStatus(int status) {
		return switch (status) {
			case 400 -> VALIDATION_FAILED;
			case 404 -> NOT_FOUND;
			case 405 -> METHOD_NOT_ALLOWED;
			case 413 -> PAYLOAD_TOO_LARGE;
			case 415 -> UNSUPPORTED_MEDIA_TYPE;
			default -> status >= 500 ? INTERNAL_ERROR : MALFORMED_REQUEST;
		};
	}

}
