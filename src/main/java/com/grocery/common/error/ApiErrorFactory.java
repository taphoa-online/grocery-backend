package com.grocery.common.error;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * P4 — Dựng body lỗi RFC 9457 (data-model.md §2). Hàm pure: thời điểm và traceId được truyền vào.
 */
public final class ApiErrorFactory {

	public static final String TYPE = "about:blank";

	public static final String FALLBACK_DETAIL = "Đã có lỗi xảy ra, vui lòng thử lại sau";

	private static final Map<Integer, String> TITLES = Map.ofEntries(
			Map.entry(400, "Bad Request"),
			Map.entry(401, "Unauthorized"),
			Map.entry(403, "Forbidden"),
			Map.entry(404, "Not Found"),
			Map.entry(405, "Method Not Allowed"),
			Map.entry(406, "Not Acceptable"),
			Map.entry(409, "Conflict"),
			Map.entry(413, "Content Too Large"),
			Map.entry(415, "Unsupported Media Type"),
			Map.entry(422, "Unprocessable Content"),
			Map.entry(429, "Too Many Requests"),
			Map.entry(500, "Internal Server Error"),
			Map.entry(503, "Service Unavailable"));

	private ApiErrorFactory() {
	}

	public static ApiError create(ErrorCodeSpec code, String detail, String path, String traceId, Instant now,
			List<FieldErrorItem> fieldErrors) {
		int status = code.httpStatus();
		return new ApiError(
				TYPE,
				titleFor(status),
				status,
				(detail == null || detail.isBlank()) ? FALLBACK_DETAIL : detail,
				instanceOf(path),
				code.name(),
				traceId,
				now,
				FieldErrorOrdering.sort(fieldErrors));
	}

	/** Tên chuẩn của mã trạng thái HTTP; mã không có trong bảng → {@code "Error"}. */
	public static String titleFor(int status) {
		return TITLES.getOrDefault(status, "Error");
	}

	private static String instanceOf(String path) {
		if (path == null || path.isBlank()) {
			return "/";
		}
		int q = path.indexOf('?');
		String clean = q >= 0 ? path.substring(0, q) : path;
		return clean.isEmpty() ? "/" : clean;
	}

}
