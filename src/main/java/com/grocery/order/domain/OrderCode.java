package com.grocery.order.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Mã đơn cho khách, dạng {@code DH7K2M9QXW}: ngẫu nhiên nên không dò được và không lộ số đơn mỗi ngày. Cũng là nội dung
 * chuyển khoản.
 */
public record OrderCode(String value) {

	/** Không có 0, 1, I, L, O để khách đọc và gõ lại không nhầm. */
	static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

	public static final int ALPHABET_SIZE = ALPHABET.length();

	public static final int RANDOM_LENGTH = 8;

	private static final String PREFIX = "DH";

	private static final Pattern FORMAT = Pattern.compile(PREFIX + "[" + ALPHABET + "]{" + RANDOM_LENGTH + "}");

	private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

	public OrderCode {
		if (value == null || !FORMAT.matcher(value).matches()) {
			throw new IllegalArgumentException("Mã đơn sai định dạng");
		}
	}

	/** @param indexes {@link #RANDOM_LENGTH} số ngẫu nhiên trong khoảng 0 – {@link #ALPHABET_SIZE} (không gồm) */
	public static OrderCode of(int[] indexes) {
		StringBuilder code = new StringBuilder(PREFIX);
		for (int index : indexes) {
			code.append(ALPHABET.charAt(index));
		}
		return new OrderCode(code.toString());
	}

	/** Mã khách gõ: bỏ khoảng trắng, không phân biệt hoa thường. Sai định dạng → rỗng. */
	public static Optional<OrderCode> parse(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String code = SPACES.matcher(raw).replaceAll("").toUpperCase(Locale.ROOT);
		return FORMAT.matcher(code).matches() ? Optional.of(new OrderCode(code)) : Optional.empty();
	}

}
