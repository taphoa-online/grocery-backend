package com.grocery.common.error;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * P3 — Sắp xếp lỗi theo trường theo thứ tự ổn định: theo tên trường (chỉ số mảng so dạng số,
 * {@code items[2]} trước {@code items[10]}), rồi theo mã lý do. Không sửa list đầu vào.
 */
public final class FieldErrorOrdering {

	private static final Comparator<FieldErrorItem> ORDER = Comparator
			.comparing((FieldErrorItem e) -> e.field() == null ? "" : e.field(), FieldErrorOrdering::compareNatural)
			.thenComparing(e -> e.reason() == null ? "" : e.reason());

	private FieldErrorOrdering() {
	}

	public static List<FieldErrorItem> sort(List<FieldErrorItem> errors) {
		if (errors == null || errors.isEmpty()) {
			return List.of();
		}
		List<FieldErrorItem> copy = new ArrayList<>(errors);
		copy.sort(ORDER);
		return List.copyOf(copy);
	}

	/** So sánh chuỗi, đoạn chữ số được so theo giá trị số. */
	static int compareNatural(String a, String b) {
		int i = 0;
		int j = 0;
		while (i < a.length() && j < b.length()) {
			char ca = a.charAt(i);
			char cb = b.charAt(j);
			if (Character.isDigit(ca) && Character.isDigit(cb)) {
				int si = i;
				int sj = j;
				while (i < a.length() && Character.isDigit(a.charAt(i))) {
					i++;
				}
				while (j < b.length() && Character.isDigit(b.charAt(j))) {
					j++;
				}
				String na = stripLeadingZeros(a.substring(si, i));
				String nb = stripLeadingZeros(b.substring(sj, j));
				int cmp = na.length() != nb.length() ? Integer.compare(na.length(), nb.length()) : na.compareTo(nb);
				if (cmp != 0) {
					return cmp;
				}
			}
			else {
				if (ca != cb) {
					return Character.compare(ca, cb);
				}
				i++;
				j++;
			}
		}
		return Integer.compare(a.length() - i, b.length() - j);
	}

	private static String stripLeadingZeros(String digits) {
		int k = 0;
		while (k < digits.length() - 1 && digits.charAt(k) == '0') {
			k++;
		}
		return digits.substring(k);
	}

}
