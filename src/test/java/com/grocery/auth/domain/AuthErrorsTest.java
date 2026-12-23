package com.grocery.auth.domain;

import com.grocery.auth.AuthErrorCode;
import com.grocery.auth.domain.TokenTime.TokenTimeResult;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthErrorsTest {

	@Test
	void expiredTokenAsksClientToRefresh() {
		assertThat(AuthErrors.forTokenTime(TokenTimeResult.EXPIRED)).isEqualTo(AuthErrorCode.AUTH_TOKEN_EXPIRED);
	}

	@Test
	void invalidOrMissingTokenRequiresLogin() {
		assertThat(AuthErrors.forTokenTime(TokenTimeResult.INVALID)).isEqualTo(AuthErrorCode.AUTH_REQUIRED);
		assertThat(AuthErrors.forTokenTime(null)).isEqualTo(AuthErrorCode.AUTH_REQUIRED);
	}

	@Test
	void validTokenIsNotAnError() {
		assertThatThrownBy(() -> AuthErrors.forTokenTime(TokenTimeResult.VALID))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void authenticationFailureUsesOnlyTheExpiredMarker() {
		assertThat(AuthErrors.forAuthenticationFailure(AuthErrors.TOKEN_EXPIRED_ERROR))
			.isEqualTo(AuthErrorCode.AUTH_TOKEN_EXPIRED);
		assertThat(AuthErrors.forAuthenticationFailure("invalid_token")).isEqualTo(AuthErrorCode.AUTH_REQUIRED);
		assertThat(AuthErrors.forAuthenticationFailure("")).isEqualTo(AuthErrorCode.AUTH_REQUIRED);
		assertThat(AuthErrors.forAuthenticationFailure(null)).isEqualTo(AuthErrorCode.AUTH_REQUIRED);
	}

	@Test
	void accessDeniedAndCsrf() {
		assertThat(AuthErrors.forAccessDenied()).isEqualTo(AuthErrorCode.AUTH_FORBIDDEN);
		assertThat(AuthErrors.forMissingCsrfHeader()).isEqualTo(AuthErrorCode.AUTH_CSRF_INVALID);
	}

	@Test
	void httpStatusesMatchContract() {
		Map<AuthErrorCode, Integer> expected = Map.of(AuthErrorCode.AUTH_REQUIRED, 401,
				AuthErrorCode.AUTH_TOKEN_EXPIRED, 401, AuthErrorCode.AUTH_SESSION_EXPIRED, 401,
				AuthErrorCode.AUTH_REFRESH_RETRY, 409, AuthErrorCode.AUTH_FORBIDDEN, 403,
				AuthErrorCode.AUTH_CSRF_INVALID, 403, AuthErrorCode.AUTH_INVALID_CREDENTIALS, 401,
				AuthErrorCode.AUTH_LOGIN_LOCKED, 429, AuthErrorCode.AUTH_CURRENT_PASSWORD_INCORRECT, 422,
				AuthErrorCode.AUTH_PASSWORD_UNCHANGED, 422);

		assertThat(AuthErrorCode.values()).hasSize(expected.size());
		for (AuthErrorCode code : AuthErrorCode.values()) {
			assertThat(code.httpStatus()).as(code.name()).isEqualTo(expected.get(code));
		}
	}

	@Test
	void everyCodeHasVietnameseMessage() throws Exception {
		Properties messages = new Properties();
		try (InputStream in = getClass().getResourceAsStream("/messages.properties")) {
			assertThat(in).isNotNull();
			messages.load(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		for (AuthErrorCode code : AuthErrorCode.values()) {
			assertThat(messages.getProperty(code.messageKey())).as(code.messageKey()).isNotBlank();
		}
		assertThat(messages.getProperty("error.AUTH_LOGIN_LOCKED")).contains("{retryAt}");
	}

}
