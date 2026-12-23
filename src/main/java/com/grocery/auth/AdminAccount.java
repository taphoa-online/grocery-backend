package com.grocery.auth;

import com.grocery.auth.domain.AccountStatus;
import com.grocery.auth.domain.AdminMapper.AccountView;
import com.grocery.auth.domain.AdminRole;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

/**
 * Bảng {@code admin_account} (data-model.md §1). Chỉ giữ dữ liệu; quy tắc nằm ở {@code auth.domain}.
 */
@Entity
public class AdminAccount {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String email;

	private String displayName;

	private String passwordHash;

	@Enumerated(EnumType.STRING)
	private AdminRole role;

	@Enumerated(EnumType.STRING)
	private AccountStatus status;

	private Instant passwordChangedAt;

	private Instant lastLoginAt;

	private Instant createdAt;

	private Instant updatedAt;

	protected AdminAccount() {
	}

	public AdminAccount(String email, String displayName, String passwordHash, AdminRole role, Instant now) {
		this.email = email;
		this.displayName = displayName;
		this.passwordHash = passwordHash;
		this.role = role;
		this.status = AccountStatus.ACTIVE;
		this.passwordChangedAt = now;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void recordLogin(Instant now) {
		this.lastLoginAt = now;
		this.updatedAt = now;
	}

	/** Băm lại cùng mật khẩu bằng tham số mới (không phải đổi mật khẩu). */
	public void rehashPassword(String newHash, Instant now) {
		this.passwordHash = newHash;
		this.updatedAt = now;
	}

	public void changePassword(String newHash, Instant now) {
		this.passwordHash = newHash;
		this.passwordChangedAt = now;
		this.updatedAt = now;
	}

	public AccountView toView() {
		return new AccountView(id, email, displayName, role, status);
	}

	public Long getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public AdminRole getRole() {
		return role;
	}

	public AccountStatus getStatus() {
		return status;
	}

}
