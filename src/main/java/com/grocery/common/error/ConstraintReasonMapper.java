package com.grocery.common.error;

import java.lang.reflect.Array;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * P1 — Map một vi phạm ràng buộc thành mã lý do ổn định + tham số (data-model.md §3).
 * Hàm pure: không phụ thuộc Spring hay Jakarta Validation. Kết quả chưa có {@code message};
 * thông điệp được điền sau bằng {@link MessageTemplates}.
 */
public final class ConstraintReasonMapper {

	public static final String REQUIRED = "REQUIRED";
	public static final String TOO_LONG = "TOO_LONG";
	public static final String TOO_SHORT = "TOO_SHORT";
	public static final String MIN = "MIN";
	public static final String MAX = "MAX";
	public static final String INVALID_FORMAT = "INVALID_FORMAT";
	public static final String INVALID_TYPE = "INVALID_TYPE";
	public static final String INVALID = "INVALID";

	private ConstraintReasonMapper() {
	}

	public static FieldErrorItem map(ConstraintViolationInfo v) {
		Map<String, Object> attrs = v.attributes() == null ? Map.of() : v.attributes();
		String name = v.constraintName() == null ? "" : v.constraintName().strip();

		return switch (name) {
			case "NotNull", "NotBlank", "NotEmpty" -> item(v, REQUIRED, Map.of());
			case "Size", "Length" -> sizeItem(v, attrs);
			case "Min", "DecimalMin" -> item(v, MIN, param("min", attrs.get("value")));
			case "Positive" -> item(v, MIN, Map.of("min", 1));
			case "PositiveOrZero" -> item(v, MIN, Map.of("min", 0));
			case "Max", "DecimalMax" -> item(v, MAX, param("max", attrs.get("value")));
			case "Negative" -> item(v, MAX, Map.of("max", -1));
			case "NegativeOrZero" -> item(v, MAX, Map.of("max", 0));
			case "Pattern", "Email", "Digits" -> item(v, INVALID_FORMAT, Map.of());
			case "typeMismatch", "TypeMismatch" -> item(v, INVALID_TYPE, Map.of());
			default -> item(v, INVALID, Map.of());
		};
	}

	/**
	 * Độ dài/số phần tử của giá trị bị từ chối (chuỗi, collection, map, mảng); null nếu không đo được.
	 */
	public static Integer sizeOf(Object value) {
		if (value instanceof CharSequence s) {
			return s.length();
		}
		if (value instanceof Collection<?> c) {
			return c.size();
		}
		if (value instanceof Map<?, ?> m) {
			return m.size();
		}
		if (value != null && value.getClass().isArray()) {
			return Array.getLength(value);
		}
		return null;
	}

	private static FieldErrorItem sizeItem(ConstraintViolationInfo v, Map<String, Object> attrs) {
		Integer size = v.actualSize();
		if (size != null && attrs.get("max") instanceof Number max && size > max.longValue()) {
			return item(v, TOO_LONG, Map.of("max", max));
		}
		if (size != null && attrs.get("min") instanceof Number min && size < min.longValue()) {
			return item(v, TOO_SHORT, Map.of("min", min));
		}
		return item(v, INVALID, Map.of());
	}

	private static Map<String, Object> param(String key, Object value) {
		Map<String, Object> params = new LinkedHashMap<>();
		if (value != null) {
			params.put(key, value);
		}
		return params;
	}

	private static FieldErrorItem item(ConstraintViolationInfo v, String reason, Map<String, Object> params) {
		return new FieldErrorItem(v.field(), reason, params, null);
	}

}
