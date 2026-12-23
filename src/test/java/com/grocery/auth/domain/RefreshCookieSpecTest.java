package com.grocery.auth.domain;

import com.grocery.auth.domain.RefreshCookieSpec.CookieSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefreshCookieSpecTest {

	@Test
	void issueIsSessionCookieLockedDown() {
		CookieSpec c = RefreshCookieSpec.issue("thẻ-mờ", true);

		assertThat(c.name()).isEqualTo("admin_refresh");
		assertThat(c.value()).isEqualTo("thẻ-mờ");
		assertThat(c.httpOnly()).isTrue();
		assertThat(c.secure()).isTrue();
		assertThat(c.sameSite()).isEqualTo("Strict");
		assertThat(c.path()).isEqualTo("/api/admin/auth");
		assertThat(c.maxAgeSeconds()).as("cookie phiên: không Max-Age").isNull();
	}

	@Test
	void secureFollowsConfig() {
		assertThat(RefreshCookieSpec.issue("x", false).secure()).isFalse();
	}

	@Test
	void clearUsesSameNameAndPathWithZeroMaxAge() {
		CookieSpec c = RefreshCookieSpec.clear(false);

		assertThat(c.name()).isEqualTo("admin_refresh");
		assertThat(c.value()).isEmpty();
		assertThat(c.path()).isEqualTo("/api/admin/auth");
		assertThat(c.maxAgeSeconds()).isZero();
		assertThat(c.httpOnly()).isTrue();
		assertThat(c.sameSite()).isEqualTo("Strict");
	}

	@Test
	void blankTokenIsRejected() {
		assertThatThrownBy(() -> RefreshCookieSpec.issue("", true)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> RefreshCookieSpec.issue(null, true)).isInstanceOf(IllegalArgumentException.class);
	}

}
