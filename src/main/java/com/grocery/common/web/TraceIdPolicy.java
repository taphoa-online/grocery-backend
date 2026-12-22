package com.grocery.common.web;

import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * P5 — Chọn mã truy vết cho một request: dùng lại {@code X-Request-Id} của client nếu an toàn,
 * ngược lại sinh mới. Chỉ nhận {@code [A-Za-z0-9_-]{1,64}} để chặn chèn ký tự xuống dòng giả mạo log.
 */
public final class TraceIdPolicy {

	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

	private TraceIdPolicy() {
	}

	public static String resolve(String incoming, Supplier<String> generator) {
		if (incoming != null && VALID.matcher(incoming).matches()) {
			return incoming;
		}
		return generator.get();
	}

}
