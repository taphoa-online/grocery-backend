package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;
import com.grocery.auth.domain.AuthRules.LoginOutcome;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRulesTest {

	@Nested
	class Login {

		@Test
		void activeAndCorrectPasswordSucceeds() {
			assertThat(AuthRules.loginOutcome(AccountStatus.ACTIVE, true)).isEqualTo(LoginOutcome.SUCCESS);
		}

		@Test
		void allFailuresLookTheSame() {
			// SC-005: email không tồn tại, sai mật khẩu, bị vô hiệu hoá → cùng một kết quả
			assertThat(AuthRules.loginOutcome(null, false)).isEqualTo(LoginOutcome.INVALID_CREDENTIALS);
			assertThat(AuthRules.loginOutcome(null, true)).isEqualTo(LoginOutcome.INVALID_CREDENTIALS);
			assertThat(AuthRules.loginOutcome(AccountStatus.ACTIVE, false)).isEqualTo(LoginOutcome.INVALID_CREDENTIALS);
			assertThat(AuthRules.loginOutcome(AccountStatus.DISABLED, true)).isEqualTo(LoginOutcome.INVALID_CREDENTIALS);
			assertThat(AuthRules.loginOutcome(AccountStatus.DISABLED, false)).isEqualTo(LoginOutcome.INVALID_CREDENTIALS);
		}

	}

	@Nested
	class PasswordChange {

		@Test
		void correctAndDifferentIsAllowed() {
			assertThat(AuthRules.checkPasswordChange(true, "mat-khau-cu", "mat-khau-moi")).isEmpty();
		}

		@Test
		void wrongCurrentPassword() {
			assertThat(AuthRules.checkPasswordChange(false, "sai", "mat-khau-moi"))
				.contains(AuthErrorCode.AUTH_CURRENT_PASSWORD_INCORRECT);
		}

		@Test
		void wrongCurrentWinsOverUnchanged() {
			assertThat(AuthRules.checkPasswordChange(false, "mat-khau-cu", "mat-khau-cu"))
				.contains(AuthErrorCode.AUTH_CURRENT_PASSWORD_INCORRECT);
		}

		@Test
		void unchanged() {
			assertThat(AuthRules.checkPasswordChange(true, "mat-khau-cu", "mat-khau-cu"))
				.contains(AuthErrorCode.AUTH_PASSWORD_UNCHANGED);
		}

		@Test
		void caseAndTrailingSpaceMakeItDifferent() {
			assertThat(AuthRules.checkPasswordChange(true, "mat-khau-cu", "Mat-khau-cu")).isEmpty();
			assertThat(AuthRules.checkPasswordChange(true, "mat-khau-cu", "mat-khau-cu ")).isEmpty();
		}

	}

}
