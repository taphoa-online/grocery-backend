package com.grocery.common.error;

/**
 * Hợp đồng chung cho mọi enum mã lỗi (data-model.md §1).
 * <p>
 * {@link ErrorCode} chứa các mã chung; mỗi tính năng khai báo mã nghiệp vụ trong enum riêng
 * implement interface này (vd. {@code ProductErrorCode}). Tên mã phải duy nhất trên mọi enum và
 * không bao giờ đổi — đó là hợp đồng với frontend.
 */
public interface ErrorCodeSpec {

	/** Mã lỗi ổn định, viết hoa, vd. {@code VALIDATION_FAILED}. Enum tự có sẵn. */
	String name();

	/** Mã trạng thái HTTP trả về. */
	int httpStatus();

	/** Khoá thông điệp tiếng Việt trong {@code messages.properties}. */
	default String messageKey() {
		return "error." + name();
	}

}
