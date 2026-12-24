package com.grocery.order.domain;

/**
 * Phí giao: một mức cho mọi nơi, miễn phí khi tiền hàng đủ lớn.
 *
 * @param fee      phí giao, đơn vị đồng
 * @param freeFrom tiền hàng từ mức này thì miễn phí; {@code null} = không bao giờ miễn phí
 */
public record ShippingPolicy(long fee, Long freeFrom) {

	public ShippingPolicy {
		if (fee < 0 || (freeFrom != null && freeFrom < 0)) {
			throw new IllegalArgumentException("Phí giao và mức miễn phí không được âm");
		}
	}

	public long feeOf(long subtotal) {
		return freeFrom != null && subtotal >= freeFrom ? 0 : fee;
	}

}
