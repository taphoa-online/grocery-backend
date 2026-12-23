package com.grocery.auth;

import com.grocery.auth.domain.AccessTokenClaims;
import com.grocery.auth.domain.AuthErrors;
import com.grocery.auth.domain.JwtSecretPolicy;
import com.grocery.auth.domain.TokenTime;
import com.grocery.auth.domain.TokenTime.TokenTimeResult;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Clock;
import java.time.Duration;

/**
 * Ký và kiểm access token HS256 (research R6, R7). Kiểm thời gian bằng hàm pure {@link TokenTime} với
 * {@link Clock} của ứng dụng (test dùng đồng hồ giả được) thay cho validator mặc định.
 */
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
class JwtConfig {

	private final SecretKey key;

	private final AuthProperties properties;

	JwtConfig(AuthProperties properties) {
		this.properties = properties;
		this.key = signingKey(properties.jwt().secret());
	}

	/** Kiểm {@code JWT_SECRET} lúc khởi động; sai thì dừng ứng dụng. Thông báo không chứa giá trị khoá. */
	static SecretKey signingKey(String secret) {
		JwtSecretPolicy.check(secret).ifPresent(violation -> {
			throw new IllegalStateException("Biến môi trường JWT_SECRET không hợp lệ (" + violation
					+ "): cần base64 của ít nhất " + JwtSecretPolicy.MIN_BYTES
					+ " byte ngẫu nhiên, sinh bằng `openssl rand -base64 32`");
		});
		return new SecretKeySpec(JwtSecretPolicy.keyBytes(secret), "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder() {
		return new NimbusJwtEncoder(new ImmutableSecret<>(key));
	}

	@Bean
	JwtDecoder jwtDecoder(Clock clock) {
		// Chỉ nhận HS256: thẻ alg=none hay thuật toán khác bị từ chối khi giải mã.
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtIssuerValidator(properties.jwt().issuer()),
				new TokenTimeValidator(clock, properties.jwt().accessTtl())));
		return decoder;
	}

	/** Claim {@code role} → quyền {@code ROLE_<role>}; tên người dùng = {@code sub} (id tài khoản). */
	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(AccessTokenClaims.ROLE);
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

	/** Nối dây: gọi {@link TokenTime#check}; hết hạn mang mã riêng để trả {@code AUTH_TOKEN_EXPIRED}. */
	static final class TokenTimeValidator implements OAuth2TokenValidator<Jwt> {

		private final Clock clock;

		private final Duration maxTtl;

		TokenTimeValidator(Clock clock, Duration maxTtl) {
			this.clock = clock;
			this.maxTtl = maxTtl;
		}

		@Override
		public OAuth2TokenValidatorResult validate(Jwt jwt) {
			TokenTimeResult result = TokenTime.check(jwt.getIssuedAt(), jwt.getExpiresAt(), clock.instant(), maxTtl);
			return switch (result) {
				case VALID -> OAuth2TokenValidatorResult.success();
				case EXPIRED -> OAuth2TokenValidatorResult
					.failure(new OAuth2Error(AuthErrors.TOKEN_EXPIRED_ERROR, "Access token đã hết hạn", null));
				case INVALID -> OAuth2TokenValidatorResult
					.failure(new OAuth2Error("invalid_token", "Thời gian của access token không hợp lệ", null));
			};
		}

	}

}
