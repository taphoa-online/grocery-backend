package com.grocery.auth;

import com.grocery.auth.AuthService.Tokens;
import com.grocery.auth.domain.AccessTokenClaims;
import com.grocery.auth.domain.AdminMapper.AdminMe;
import com.grocery.auth.domain.RefreshCookieSpec;
import com.grocery.auth.domain.RefreshCookieSpec.CookieSpec;
import com.grocery.auth.dto.ChangePasswordRequest;
import com.grocery.auth.dto.LoginRequest;
import com.grocery.auth.dto.TokenResponse;
import com.grocery.common.error.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Đăng nhập quản trị (contracts/auth-admin.md). Chỉ nối dây: đọc request → gọi service → ghi cookie. */
@RestController
@RequestMapping(AuthController.BASE)
class AuthController {

	static final String BASE = "/api/admin/auth";

	private final AuthService service;

	private final boolean secureCookie;

	AuthController(AuthService service, AuthProperties properties) {
		this.service = service;
		this.secureCookie = properties.cookie().secure();
	}

	@PostMapping("/login")
	ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		Tokens tokens = service.login(request.email(), request.password());
		return withRefreshCookie(tokens);
	}

	/** Mọi lỗi 401 kèm cookie xoá: thẻ đã vô dụng, trình duyệt không cần gửi lại. */
	@PostMapping("/refresh")
	ResponseEntity<TokenResponse> refresh(
			@CookieValue(name = RefreshCookieSpec.NAME, required = false) String refreshToken,
			HttpServletResponse response) {
		try {
			return withRefreshCookie(service.refresh(refreshToken));
		}
		catch (BusinessException ex) {
			if (ex.errorCode().httpStatus() == 401) {
				response.addHeader(HttpHeaders.SET_COOKIE, header(RefreshCookieSpec.clear(secureCookie)));
			}
			throw ex;
		}
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(name = RefreshCookieSpec.NAME, required = false) String refreshToken) {
		service.logout(refreshToken);
		return ResponseEntity.noContent()
			.header(HttpHeaders.SET_COOKIE, header(RefreshCookieSpec.clear(secureCookie)))
			.build();
	}

	@GetMapping("/me")
	AdminMe me(@AuthenticationPrincipal Jwt jwt) {
		return service.me(accountId(jwt));
	}

	@PutMapping("/password")
	ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ChangePasswordRequest request) {
		service.changePassword(accountId(jwt), sessionId(jwt), request.currentPassword(), request.newPassword());
		return ResponseEntity.noContent().build();
	}

	static UUID sessionId(Jwt jwt) {
		return UUID.fromString(jwt.getClaimAsString(AccessTokenClaims.SESSION_ID));
	}

	static long accountId(Jwt jwt) {
		return Long.parseLong(jwt.getSubject());
	}

	private ResponseEntity<TokenResponse> withRefreshCookie(Tokens tokens) {
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, header(RefreshCookieSpec.issue(tokens.refreshToken(), secureCookie)))
			.body(tokens.body());
	}

	private static String header(CookieSpec spec) {
		ResponseCookie.ResponseCookieBuilder b = ResponseCookie.from(spec.name(), spec.value())
			.httpOnly(spec.httpOnly())
			.secure(spec.secure())
			.sameSite(spec.sameSite())
			.path(spec.path());
		if (spec.maxAgeSeconds() != null) {
			b.maxAge(spec.maxAgeSeconds());
		}
		return b.build().toString();
	}

}
