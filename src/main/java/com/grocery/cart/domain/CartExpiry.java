package com.grocery.cart.domain;

import java.time.Duration;
import java.time.Instant;

/** Hạn dùng của giỏ khách vãng lai: tính lại mỗi lần sửa giỏ, chỉ xem thì không gia hạn. */
public final class CartExpiry {

	static final Duration TTL = Duration.ofDays(30);

	private CartExpiry() {
	}

	public static Instant next(Instant now) {
		return now.plus(TTL);
	}

	/** Đúng bằng {@code expiresAt} là đã hết hạn. */
	public static boolean isActive(Instant expiresAt, Instant now) {
		return now.isBefore(expiresAt);
	}

}
