package com.grocery.auth.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccessTokenClaimsTest {

	static final UUID SID = UUID.fromString("6f1c2d3e-0000-4000-8000-000000000001");

	static final Instant NOW = Instant.parse("2026-12-23T10:00:00.789Z");

	static Map<String, Object> build() {
		return AccessTokenClaims.build("grocery-backend", 42L, AdminRole.ADMIN, SID, "jti-1", NOW, Duration.ofMinutes(5));
	}

	@Test
	void containsExactlyTheAgreedClaims() {
		assertThat(build()).containsOnlyKeys("iss", "sub", "role", "sid", "jti", "iat", "exp");
	}

	@Test
	void neverContainsPersonalData() {
		assertThat(build()).doesNotContainKeys("email", "name", "displayName", "password");
	}

	@Test
	void values() {
		Map<String, Object> c = build();
		assertThat(c).containsEntry("iss", "grocery-backend")
			.containsEntry("sub", "42")
			.containsEntry("role", "ADMIN")
			.containsEntry("sid", SID.toString())
			.containsEntry("jti", "jti-1");
	}

	@Test
	void timesAreWholeSecondsAndExactlyTtlApart() {
		Map<String, Object> c = build();
		Instant iat = (Instant) c.get("iat");
		Instant exp = (Instant) c.get("exp");
		assertThat(iat).isEqualTo(Instant.parse("2026-12-23T10:00:00Z"));
		assertThat(Duration.between(iat, exp)).isEqualTo(Duration.ofMinutes(5));
	}

	@Test
	void requiredInputsAreChecked() {
		assertThatThrownBy(() -> AccessTokenClaims.build("i", 1L, null, SID, "j", NOW, Duration.ofMinutes(5)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> AccessTokenClaims.build("i", 1L, AdminRole.ADMIN, null, "j", NOW, Duration.ofMinutes(5)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> AccessTokenClaims.build("i", 1L, AdminRole.ADMIN, SID, "j", NOW, Duration.ZERO))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
