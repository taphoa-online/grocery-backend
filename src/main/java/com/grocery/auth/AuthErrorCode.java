package com.grocery.auth;

import com.grocery.common.error.ErrorCodeSpec;

/**
 * Mã lỗi của đăng nhập quản trị (contracts/auth-admin.md). Tên mã là hợp đồng với grocery-cms: không đổi
 * tên, không xoá. Thông điệp tiếng Việt ở {@code messages.properties} khoá {@code error.<MÃ>}.
 */
public enum AuthErrorCode implements ErrorCodeSpec {

	/** Không có / sai / giả mạo access token; refresh token không dùng được; tài khoản bị vô hiệu hoá. */
	AUTH_REQUIRED(401),

	/** Access token quá hạn 5 phút → CMS gia hạn rồi gửi lại. */
	AUTH_TOKEN_EXPIRED(401),

	/** Gia hạn khi phiên quá 30 phút không thao tác hoặc quá 12 giờ → đăng nhập lại. */
	AUTH_SESSION_EXPIRED(401),

	/** Gia hạn bằng thẻ vừa xoay (&lt; 10 giây, hai tab) → chờ rồi thử lại. */
	AUTH_REFRESH_RETRY(409),

	/** Token hợp lệ nhưng vai trò không đủ. */
	AUTH_FORBIDDEN(403),

	/** {@code /login}, {@code /refresh}, {@code /logout} thiếu header {@code X-Requested-With}. */
	AUTH_CSRF_INVALID(403),

	/** Email không tồn tại / sai mật khẩu / tài khoản vô hiệu hoá — cùng một phản hồi. */
	AUTH_INVALID_CREDENTIALS(401),

	/** Sai quá số lần cho phép, tạm khoá. Tham số {@code retryAt}; header {@code Retry-After}. */
	AUTH_LOGIN_LOCKED(429),

	/** Đổi mật khẩu: mật khẩu hiện tại sai. */
	AUTH_CURRENT_PASSWORD_INCORRECT(422),

	/** Đổi mật khẩu: mật khẩu mới trùng mật khẩu hiện tại. */
	AUTH_PASSWORD_UNCHANGED(422);

	private final int httpStatus;

	AuthErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

}
