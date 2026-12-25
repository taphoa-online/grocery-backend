package com.grocery.auth;

import com.grocery.auth.domain.AdminMapper.AdminMe;
import com.grocery.auth.domain.BootstrapDecision.BootstrapConfig;
import com.grocery.auth.dto.TokenResponse;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Đăng nhập quản trị (contracts/auth-admin.md). Lỗi nghiệp vụ ném {@code BusinessException(AuthErrorCode)}. */
public interface AuthService {

	/** Thẻ vừa phát: body cho client và refresh token gốc để đặt vào cookie. */
	record Tokens(TokenResponse body, String refreshToken) {

		@Override
		public String toString() {
			return "Tokens[" + body + ", refreshToken=***]";
		}

	}

	/** @param email đã chuẩn hoá */
	Tokens login(String email, String password);

	Tokens refresh(String rawRefreshToken);

	/** Thu hồi phiên của refresh token nếu có; thẻ thiếu / rác / không tồn tại thì bỏ qua. */
	void logout(String rawRefreshToken);

	AdminMe me(long accountId);

	/** Tên hiển thị theo id tài khoản, kể cả tài khoản đã khoá — để hiện ai đã thao tác. */
	Map<Long, String> displayNames(Collection<Long> accountIds);

	/**
	 * Đổi mật khẩu: giữ phiên {@code currentSessionId}, thu hồi mọi phiên khác của tài khoản. Sai mật khẩu hiện
	 * tại được tính vào bộ đếm tạm khoá như đăng nhập sai.
	 */
	void changePassword(long accountId, UUID currentSessionId, String currentPassword, String newPassword);

	/** Tạo tài khoản quản trị đầu tiên khi chưa có (research R11). */
	void bootstrapAdmin(BootstrapConfig config);

}
