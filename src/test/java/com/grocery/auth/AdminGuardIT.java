package com.grocery.auth;

import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import com.grocery.support.TestSecurityConfig;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.grocery.support.HttpApi.AUTH;
import static org.assertj.core.api.Assertions.assertThat;

/** US3 — mọi API quản trị bị khoá khi chưa đăng nhập; API công khai vẫn mở (FR-001, FR-010, FR-011). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class AdminGuardIT {

	private static final Set<String> COOKIE_ENDPOINTS = Set.of(AUTH + "/login", AUTH + "/refresh", AUTH + "/logout");

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mappings;

	@Autowired
	AuthProperties properties;

	@BeforeEach
	void setUp() {
		new AuthTestData(jdbc, encoder).reset();
	}

	HttpApi newApi() {
		return new HttpApi(env.getProperty("local.server.port"));
	}

	record Endpoint(String method, String path) {
	}

	/** Mọi endpoint dưới /api/admin (trừ ba endpoint đăng nhập dùng cookie), {var} thay bằng 1. */
	List<Endpoint> adminEndpoints() {
		List<Endpoint> out = new ArrayList<>();
		mappings.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().stream()
			.filter(p -> p.startsWith("/api/admin/"))
			.filter(p -> !COOKIE_ENDPOINTS.contains(p))
			.forEach(p -> {
				String path = p.replaceAll("\\{[^}]+}", "1");
				Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
				methods.forEach(m -> out.add(new Endpoint(m.name(), path)));
			}));
		return out;
	}

	@Test
	void everyAdminEndpointRequiresLogin() {
		List<Endpoint> endpoints = adminEndpoints();
		assertThat(endpoints).as("phải tìm thấy endpoint quản trị danh mục và /me")
			.contains(new Endpoint("GET", "/api/admin/categories"), new Endpoint("POST", "/api/admin/products"), new Endpoint("GET", AUTH + "/me"));

		HttpApi api = newApi();
		for (Endpoint e : endpoints) {
			String body = Set.of("POST", "PUT", "PATCH").contains(e.method()) ? "{}" : null;
			api.send(e.method(), e.path(), body).assertProblem(401, "AUTH_REQUIRED");
		}
	}

	@Test
	void forgedTokensAreRejected() throws Exception {
		Instant now = Instant.now();
		String sub = "1";
		byte[] otherKey = "khoa-khac-hoan-toan-khong-phai-cua-he-thong".getBytes();
		byte[] realKey = Base64.getDecoder().decode(properties.jwt().secret().strip());

		List<String> forged = List.of(
				// ký bằng khoá khác
				sign(otherKey, claims(sub, "grocery-backend", now, now.plus(Duration.ofMinutes(5)))),
				// alg=none
				new PlainJWT(claims(sub, "grocery-backend", now, now.plus(Duration.ofMinutes(5)))).serialize(),
				// đúng khoá nhưng sai issuer
				sign(realKey, claims(sub, "ke-gia-mao", now, now.plus(Duration.ofMinutes(5)))),
				// đúng khoá nhưng thời hạn 1 ngày (vượt 5 phút)
				sign(realKey, claims(sub, "grocery-backend", now, now.plus(Duration.ofDays(1)))),
				// rác
				"khong.phai.jwt");

		for (String token : forged) {
			newApi().withToken(token).get("/api/admin/categories").assertProblem(401, "AUTH_REQUIRED");
		}
	}

	@Test
	void validTokenOpensAdminApi() {
		newApi().loginAsAdmin().get("/api/admin/categories").assertStatus(200);
	}

	@Test
	void publicEndpointsStayOpen() {
		HttpApi anonymous = newApi();
		anonymous.get("/api/categories").assertStatus(200);
		anonymous.get("/api/categories/khong-co/products").assertProblem(404, "CATEGORY_NOT_FOUND");
		anonymous.get("/api/products/khong-co").assertProblem(404, "PRODUCT_NOT_FOUND");
		anonymous.get("/api/images/khong-co").assertProblem(404, "NOT_FOUND");
		anonymous.get("/actuator/health").assertStatus(200);
	}

	@Test
	void unknownPathIsHiddenUntilLoggedIn() {
		newApi().get("/api/khong-ton-tai").assertProblem(401, "AUTH_REQUIRED");
		newApi().loginAsAdmin().get("/api/khong-ton-tai").assertProblem(404, "NOT_FOUND");
	}

	@Test
	void missingRoleIsForbidden() {
		newApi().loginAsAdmin().get(TestSecurityConfig.NEEDS_STAFF).assertProblem(403, "AUTH_FORBIDDEN");
	}

	private static JWTClaimsSet claims(String sub, String issuer, Instant iat, Instant exp) {
		return new JWTClaimsSet.Builder().subject(sub)
			.issuer(issuer)
			.claim("role", "ADMIN")
			.claim("sid", UUID.randomUUID().toString())
			.jwtID(UUID.randomUUID().toString())
			.issueTime(Date.from(iat))
			.expirationTime(Date.from(exp))
			.build();
	}

	private static String sign(byte[] key, JWTClaimsSet claims) throws Exception {
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		jwt.sign(new MACSigner(key));
		return jwt.serialize();
	}

}
