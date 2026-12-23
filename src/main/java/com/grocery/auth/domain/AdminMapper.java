package com.grocery.auth.domain;

/**
 * P11 — Dựng thông tin "tài khoản của tôi" trả cho CMS: chỉ email, tên hiển thị, vai trò — không id nội bộ,
 * không mật khẩu, không thông tin phiên.
 */
public final class AdminMapper {

	/** Dữ liệu tài khoản đọc từ DB (không có mật khẩu). */
	public record AccountView(long id, String email, String displayName, AdminRole role, AccountStatus status) {
	}

	/** Đối tượng {@code AdminMe} của contract. */
	public record AdminMe(String email, String displayName, String role) {
	}

	private AdminMapper() {
	}

	public static AdminMe toMe(AccountView account) {
		if (account == null) {
			return null;
		}
		return new AdminMe(account.email(), account.displayName(), account.role().name());
	}

}
