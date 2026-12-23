package com.grocery.support;

import com.grocery.auth.SecurityProblemHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chuỗi filter CHỈ có trong test cho {@code /api/__test/**} (endpoint sinh lỗi của {@code TestErrorController}):
 * cho phép gọi không cần đăng nhập, trừ {@code /api/__test/needs-staff} cần vai trò {@code STAFF} (không ai có)
 * để kiểm {@code AUTH_FORBIDDEN}. Không nằm trong src/main nên không bao giờ có trên môi trường thật.
 */
@Configuration(proxyBeanMethods = false)
public class TestSecurityConfig {

	public static final String NEEDS_STAFF = "/api/__test/needs-staff";

	@Bean
	@Order(0)
	SecurityFilterChain testEndpoints(HttpSecurity http, SecurityProblemHandlers problems,
			JwtAuthenticationConverter jwtConverter) throws Exception {
		http.securityMatcher("/api/__test/**")
			.csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(a -> a.requestMatchers(NEEDS_STAFF).hasRole("STAFF").anyRequest().permitAll())
			.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtConverter))
				.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems))
			.exceptionHandling(e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems));
		return http.build();
	}

	@RestController
	static class NeedsStaffController {

		@GetMapping(NEEDS_STAFF)
		String needsStaff() {
			return "ok";
		}

	}

}
