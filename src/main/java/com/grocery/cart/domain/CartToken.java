package com.grocery.cart.domain;

import com.grocery.common.security.SecretTokens;

import java.util.Optional;

/**
 * Mã giỏ hàng: ai cầm mã là người đó xem và sửa được giỏ, nên {@link #toString} che mã để không lọt vào log.
 */
public record CartToken(String value) {

	public CartToken {
		if (!SecretTokens.isWellFormed(value)) {
			// Không đưa giá trị vào thông điệp: thông điệp lỗi có thể được ghi log.
			throw new IllegalArgumentException("Mã giỏ sai định dạng");
		}
	}

	/** Mã mới từ {@link SecretTokens#BYTES} byte ngẫu nhiên do nơi gọi sinh. */
	public static CartToken of(byte[] randomBytes) {
		return new CartToken(SecretTokens.encode(randomBytes));
	}

	/** Đọc header client gửi; thiếu hoặc sai định dạng → rỗng, tức là chưa có giỏ. */
	public static Optional<CartToken> parse(String header) {
		return SecretTokens.isWellFormed(header) ? Optional.of(new CartToken(header)) : Optional.empty();
	}

	/** Giá trị cột {@code cart.token_hash}. */
	public String hash() {
		return SecretTokens.hash(value);
	}

	@Override
	public String toString() {
		return "CartToken[***]";
	}

}
