package com.grocery.auth;

import com.grocery.auth.domain.LoginThrottle.ThrottleState;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Bảng {@code admin_login_attempt} (data-model.md §4): bộ đếm đăng nhập sai theo email đã chuẩn hoá, kể cả
 * email không có tài khoản.
 */
@Entity
@Table(name = "admin_login_attempt")
public class LoginAttempt {

	@Id
	private String email;

	private int failedCount;

	private Instant lockedUntil;

	private Instant lastFailedAt;

	protected LoginAttempt() {
	}

	public ThrottleState toState() {
		return new ThrottleState(failedCount, lockedUntil);
	}

	public void apply(ThrottleState state, Instant now) {
		this.failedCount = state.failedCount();
		this.lockedUntil = state.lockedUntil();
		this.lastFailedAt = now;
	}

	public String getEmail() {
		return email;
	}

}
