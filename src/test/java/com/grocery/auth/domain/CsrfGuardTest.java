package com.grocery.auth.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfGuardTest {

	@ParameterizedTest
	@ValueSource(strings = { "XMLHttpRequest", "fetch", "x" })
	void anyNonBlankValueIsAllowed(String header) {
		assertThat(CsrfGuard.allowed(header)).isTrue();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "\t" })
	void missingOrBlankIsRejected(String header) {
		assertThat(CsrfGuard.allowed(header)).isFalse();
	}

	@Test
	void headerName() {
		assertThat(CsrfGuard.HEADER).isEqualTo("X-Requested-With");
	}

}
