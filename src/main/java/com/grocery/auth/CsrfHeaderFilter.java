package com.grocery.auth;

import com.grocery.auth.domain.AuthErrors;
import com.grocery.auth.domain.CsrfGuard;
import com.grocery.common.error.BusinessException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Set;

/**
 * Chống CSRF cho ba endpoint dùng cookie (research R4): thiếu {@code X-Requested-With} → 403
 * {@code AUTH_CSRF_INVALID}. Chỉ đăng ký trong {@code SecurityFilterChain} (không phải bean) để không chạy hai lần.
 */
class CsrfHeaderFilter extends OncePerRequestFilter {

	static final Set<String> COOKIE_ENDPOINTS = Set.of(AuthController.BASE + "/login", AuthController.BASE + "/refresh",
			AuthController.BASE + "/logout");

	private final HandlerExceptionResolver resolver;

	CsrfHeaderFilter(HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (requiresHeader(request) && !CsrfGuard.allowed(request.getHeader(CsrfGuard.HEADER))) {
			resolver.resolveException(request, response, null,
					new BusinessException(AuthErrors.forMissingCsrfHeader()));
			return;
		}
		chain.doFilter(request, response);
	}

	static boolean requiresHeader(HttpServletRequest request) {
		return "POST".equals(request.getMethod()) && COOKIE_ENDPOINTS.contains(request.getRequestURI());
	}

}
