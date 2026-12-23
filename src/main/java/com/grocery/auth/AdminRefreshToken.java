package com.grocery.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Bảng {@code admin_refresh_token} (data-model.md §3). Chỉ lưu SHA-256 của thẻ; thẻ gốc nằm trong cookie.
 */
@Entity
public class AdminRefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private UUID sessionId;

	/** Cột {@code CHAR(64)}. */
	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(length = 64)
	private String tokenHash;

	private Instant createdAt;

	private Instant rotatedAt;

	protected AdminRefreshToken() {
	}

	public AdminRefreshToken(UUID sessionId, String tokenHash, Instant now) {
		this.sessionId = sessionId;
		this.tokenHash = tokenHash;
		this.createdAt = now;
	}

	public void rotate(Instant now) {
		this.rotatedAt = now;
	}

	public UUID getSessionId() {
		return sessionId;
	}

	public Instant getRotatedAt() {
		return rotatedAt;
	}

}
