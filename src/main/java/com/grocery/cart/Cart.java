package com.grocery.cart;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Bảng {@code cart}. Chỉ lưu SHA-256 của mã giỏ, không khôi phục lại được mã gốc. */
@Entity
class Cart {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Cột {@code CHAR(64)}. */
	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(length = 64)
	private String tokenHash;

	private Instant expiresAt;

	private Instant createdAt;

	private Instant updatedAt;

	protected Cart() {
	}

	Cart(String tokenHash, Instant expiresAt, Instant now) {
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Mỗi lần sửa giỏ đều gia hạn. */
	void extend(Instant expiresAt, Instant now) {
		this.expiresAt = expiresAt;
		this.updatedAt = now;
	}

	Long getId() {
		return id;
	}

	Instant getExpiresAt() {
		return expiresAt;
	}

}
