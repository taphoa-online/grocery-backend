package com.grocery.auth;

import com.grocery.auth.domain.SessionPolicy.SessionTimes;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

import java.time.Instant;
import java.util.UUID;

/**
 * Bảng {@code admin_auth_session} (data-model.md §2): một lần đăng nhập. {@code id} là claim {@code sid}.
 */
@Entity
public class AdminAuthSession {

	public enum RevokeReason {
		LOGOUT, PASSWORD_CHANGED, REUSE_DETECTED
	}

	@Id
	private UUID id;

	/** Giữ dạng id (không quan hệ lazy) như {@code Category.parentId}. */
	private Long accountId;

	private Instant createdAt;

	private Instant lastRefreshedAt;

	private Instant expiresAt;

	private Instant revokedAt;

	@Enumerated(EnumType.STRING)
	private RevokeReason revokeReason;

	protected AdminAuthSession() {
	}

	public AdminAuthSession(UUID id, long accountId, SessionTimes times) {
		this.id = id;
		this.accountId = accountId;
		this.createdAt = times.createdAt();
		this.lastRefreshedAt = times.lastRefreshedAt();
		this.expiresAt = times.expiresAt();
	}

	public void refreshed(Instant now) {
		this.lastRefreshedAt = now;
	}

	/** Thu hồi một lần; phiên đã thu hồi giữ nguyên lý do cũ. */
	public boolean revoke(Instant now, RevokeReason reason) {
		if (revokedAt != null) {
			return false;
		}
		this.revokedAt = now;
		this.revokeReason = reason;
		return true;
	}

	public UUID getId() {
		return id;
	}

	public Long getAccountId() {
		return accountId;
	}

	public Instant getLastRefreshedAt() {
		return lastRefreshedAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

}
