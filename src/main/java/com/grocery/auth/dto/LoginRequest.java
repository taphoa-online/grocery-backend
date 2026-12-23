package com.grocery.auth.dto;

import com.grocery.auth.domain.Emails;
import com.grocery.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Body {@code POST /api/admin/auth/login}. Email chuẩn hoá ngay khi đọc (P1); mật khẩu giữ nguyên, không cắt
 * khoảng trắng. {@code toString} không in mật khẩu.
 */
public record LoginRequest(
		@NotBlank @Email @Size(max = Emails.MAX_LENGTH) String email,
		@NotEmpty @Size(max = PasswordPolicy.MAX_LENGTH) String password) {

	public LoginRequest {
		email = Emails.normalize(email);
	}

	@Override
	public String toString() {
		return "LoginRequest[email=" + Emails.mask(email) + ", password=***]";
	}

}
