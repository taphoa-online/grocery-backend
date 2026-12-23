package com.grocery.auth.dto;

import com.grocery.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body của {@code PUT /api/admin/auth/password}. Mật khẩu KHÔNG cắt khoảng trắng; toString không lộ mật khẩu. */
public record ChangePasswordRequest(
		@NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String currentPassword,
		@NotBlank @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH) String newPassword) {

	@Override
	public String toString() {
		return "ChangePasswordRequest[currentPassword=***, newPassword=***]";
	}

}
