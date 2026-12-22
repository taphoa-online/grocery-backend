package com.grocery.common.error;

import java.util.Map;

/**
 * P2 — Điền placeholder có tên ({@code {max}}) vào câu thông điệp.
 * <p>
 * Duyệt tuần tự một lượt: giá trị được chèn nguyên văn (không hiểu {@code $}, {@code \}), và
 * placeholder nằm trong giá trị không bị thay tiếp. Placeholder không có trong params giữ nguyên.
 * Không dùng MessageFormat nên dấu nháy đơn giữ nguyên.
 */
public final class MessageTemplates {

	private MessageTemplates() {
	}

	public static String fill(String template, Map<String, ?> params) {
		if (template == null) {
			return "";
		}
		if (params == null || params.isEmpty()) {
			return template;
		}
		StringBuilder out = new StringBuilder(template.length() + 16);
		int i = 0;
		while (i < template.length()) {
			int open = template.indexOf('{', i);
			if (open < 0) {
				out.append(template, i, template.length());
				break;
			}
			int close = template.indexOf('}', open + 1);
			if (close < 0) {
				out.append(template, i, template.length());
				break;
			}
			out.append(template, i, open);
			String name = template.substring(open + 1, close);
			if (isName(name) && params.containsKey(name)) {
				out.append(params.get(name));
			}
			else {
				out.append(template, open, close + 1);
			}
			i = close + 1;
		}
		return out.toString();
	}

	private static boolean isName(String s) {
		if (s.isEmpty()) {
			return false;
		}
		for (int k = 0; k < s.length(); k++) {
			char c = s.charAt(k);
			if (!(Character.isLetterOrDigit(c) || c == '_')) {
				return false;
			}
		}
		return true;
	}

}
