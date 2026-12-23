package com.grocery.auth;

import com.grocery.auth.domain.AuthErrors;
import com.grocery.common.error.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Lỗi 401/403 do tầng bảo mật phát hiện → {@link BusinessException} → {@code GlobalExceptionHandler} dựng body
 * RFC 9457 như mọi lỗi khác (research R5). Mã lỗi do hàm pure {@link AuthErrors} chọn.
 */
@Component
public class SecurityProblemHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final HandlerExceptionResolver resolver;

	SecurityProblemHandlers(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) {
		String errorCode = isExpired(ex) ? AuthErrors.TOKEN_EXPIRED_ERROR : null;
		resolver.resolveException(request, response, null,
				new BusinessException(AuthErrors.forAuthenticationFailure(errorCode)));
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) {
		resolver.resolveException(request, response, null, new BusinessException(AuthErrors.forAccessDenied()));
	}

	/** Chỉ "hết hạn" khi mọi lỗi của validator đều là hết hạn (thẻ vừa hết hạn vừa sai issuer → không hợp lệ). */
	private static boolean isExpired(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof JwtValidationException jve && !jve.getErrors().isEmpty()) {
				return jve.getErrors()
					.stream()
					.map(OAuth2Error::getErrorCode)
					.allMatch(AuthErrors.TOKEN_EXPIRED_ERROR::equals);
			}
		}
		return false;
	}

}
