package com.grocery.order.domain;

import com.grocery.common.security.SecretTokens;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Bảng tính tiền của đơn. {@link #id} là dấu vân tay của món, số lượng, giá, phí: khách gửi lại khi đặt để chắc chắn đơn
 * đúng như lúc họ xem. Chỉ so tổng tiền thì không đủ — đổi sang món khác cùng giá, tổng vẫn vậy.
 */
public record Quote(String id, List<QuoteLine> lines, long subtotal, long discountTotal, long shippingFee,
		long grandTotal) {

	/** @param lines đúng thứ tự hiển thị, không rỗng */
	public static Quote of(List<QuoteLine> lines, ShippingPolicy shipping) {
		if (lines.isEmpty()) {
			throw new IllegalArgumentException("Không tính tiền cho đơn rỗng");
		}
		long subtotal = lines.stream().mapToLong(QuoteLine::total).sum();
		long discount = 0;
		long fee = shipping.feeOf(subtotal);
		long grandTotal = subtotal - discount + fee;
		return new Quote(fingerprint(lines, discount, fee, grandTotal), List.copyOf(lines), subtotal, discount, fee,
				grandTotal);
	}

	/** Không phụ thuộc thứ tự món. */
	private static String fingerprint(List<QuoteLine> lines, long discount, long fee, long grandTotal) {
		String items = lines.stream()
			.sorted(Comparator.comparingLong(QuoteLine::productId))
			.map(l -> l.productId() + ":" + l.quantity() + ":" + l.unitPrice())
			.collect(Collectors.joining(","));
		return SecretTokens.hash(items + "|" + discount + "|" + fee + "|" + grandTotal);
	}

}
