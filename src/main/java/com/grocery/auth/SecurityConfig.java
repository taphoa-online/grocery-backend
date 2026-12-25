package com.grocery.auth;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Map;

/**
 * Luật truy cập (research R12) — MẶC ĐỊNH CHẶN: endpoint công khai mới phải khai báo ở đây.
 * <ol>
 * <li>{@code POST /api/admin/auth/login|refresh|logout}: ai cũng gọi được (có kiểm {@code X-Requested-With});</li>
 * <li>{@code GET /api/admin/auth/me}, {@code PUT /api/admin/auth/password}: access token hợp lệ;</li>
 * <li>{@code /api/admin/**}: access token có vai trò {@code ADMIN};</li>
 * <li>công khai: {@code GET /api/categories/**}, {@code GET /api/products/*}, {@code GET /api/images/*},
 * {@code GET /api/cart}, {@code POST /api/cart/items},
 * {@code PUT|DELETE /api/cart/items/*}, {@code GET /api/checkout}, {@code POST /api/orders},
 * {@code POST /api/orders/*&#47;lookup|cancel}, {@code /actuator/health/**}, {@code /error};</li>
 * <li>còn lại: access token hợp lệ.</li>
 * </ol>
 */
@Configuration
class SecurityConfig {

	/** Id thuật toán băm hiện hành; tăng tham số sau này = thêm id mới, mật khẩu cũ vẫn kiểm được. */
	static final String PASSWORD_ENCODER_ID = "argon2id-owasp";

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, SecurityProblemHandlers problems,
			JwtAuthenticationConverter jwtConverter,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
		String auth = AuthController.BASE;
		http.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.requestCache(AbstractHttpConfigurer::disable)
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(a -> a
				.requestMatchers(HttpMethod.POST, auth + "/login", auth + "/refresh", auth + "/logout").permitAll()
				.requestMatchers(HttpMethod.GET, auth + "/me").authenticated()
				.requestMatchers(HttpMethod.PUT, auth + "/password").authenticated()
				.requestMatchers("/api/admin/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/products/*", "/api/images/*").permitAll()
				// Giỏ hàng: ai cầm mã giỏ thì dùng được giỏ đó. Khai báo từng đường dẫn, không mở cả /api/cart/**.
				.requestMatchers(HttpMethod.GET, "/api/cart").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/cart/items").permitAll()
				.requestMatchers(HttpMethod.PUT, "/api/cart/items/*").permitAll()
				.requestMatchers(HttpMethod.DELETE, "/api/cart/items/*").permitAll()
				// Đặt hàng: xem lại và huỷ cần đúng mã đơn lẫn số điện thoại, kiểm trong OrderService.
				.requestMatchers(HttpMethod.GET, "/api/checkout").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/*/lookup", "/api/orders/*/cancel").permitAll()
				.requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
				.anyRequest().authenticated())
			.oauth2ResourceServer(o -> o.bearerTokenResolver(bearerTokenResolver())
				.jwt(j -> j.jwtAuthenticationConverter(jwtConverter))
				.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems))
			.exceptionHandling(e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems))
			.addFilterBefore(new CsrfHeaderFilter(resolver), BearerTokenAuthenticationFilter.class);
		return http.build();
	}

	/**
	 * Ba endpoint dùng cookie bỏ qua header {@code Authorization}: CMS có thể vô tình gửi kèm access token đã hết
	 * hạn khi gọi {@code /refresh} — không được để nó làm hỏng việc gia hạn.
	 */
	static BearerTokenResolver bearerTokenResolver() {
		DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
		return request -> CsrfHeaderFilter.requiresHeader(request) ? null : delegate.resolve(request);
	}

	/** Argon2id tham số OWASP: 19 MiB, 2 vòng, 1 luồng (research R8). */
	@Bean
	PasswordEncoder passwordEncoder() {
		Map<String, PasswordEncoder> encoders = Map.of(PASSWORD_ENCODER_ID,
				new Argon2PasswordEncoder(16, 32, 1, 19456, 2));
		return new DelegatingPasswordEncoder(PASSWORD_ENCODER_ID, encoders);
	}

}
