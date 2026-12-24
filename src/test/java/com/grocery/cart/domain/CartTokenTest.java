package com.grocery.cart.domain;

import com.grocery.common.security.SecretTokens;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CartTokenTest {

	private static final String VALUE = "A".repeat(43);

	@Test
	void parsesWellFormedHeader() {
		assertThat(CartToken.parse(VALUE)).contains(new CartToken(VALUE));
		assertThat(CartToken.of(new byte[SecretTokens.BYTES])).isEqualTo(new CartToken(VALUE));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
			" AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA'" })
	void anythingElseMeansNoCart(String header) {
		assertThat(CartToken.parse(header)).isEmpty();
		assertThatThrownBy(() -> new CartToken(header)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void hashIsStableAndDoesNotContainToken() {
		CartToken token = new CartToken(VALUE);

		assertThat(token.hash()).isEqualTo(new CartToken(VALUE).hash())
			.matches("[0-9a-f]{64}")
			.isNotEqualTo(new CartToken("B".repeat(43)).hash());
	}

	@Test
	void neverPrintsTheToken() {
		assertThat(new CartToken(VALUE).toString()).doesNotContain("AA");
		assertThatThrownBy(() -> new CartToken("bi-mat")).hasMessageNotContaining("bi-mat");
	}

}
