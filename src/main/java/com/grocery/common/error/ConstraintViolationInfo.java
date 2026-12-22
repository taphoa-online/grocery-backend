package com.grocery.common.error;

import java.util.Map;

/**
 * Mô tả trung lập một vi phạm ràng buộc, không phụ thuộc Spring hay Jakarta Validation.
 * {@code GlobalExceptionHandler} dựng record này từ lỗi của framework rồi đưa cho
 * {@link ConstraintReasonMapper}.
 *
 * @param field          đường dẫn trường, hoặc tên object với lỗi cấp object
 * @param constraintName tên ngắn của ràng buộc, vd. {@code NotBlank}, {@code Size}, {@code typeMismatch}
 * @param attributes     thuộc tính của ràng buộc, vd. {@code max=255}; có thể null
 * @param actualSize     độ dài/số phần tử của giá trị bị từ chối nếu đo được; null nếu không
 */
public record ConstraintViolationInfo(
		String field,
		String constraintName,
		Map<String, Object> attributes,
		Integer actualSize) {
}
