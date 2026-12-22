package com.grocery.common.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** P5 — plan.md §P5 (7 case). */
class TraceIdPolicyTest {

	private static final String GENERATED = "generated-id";

	private static String resolve(String incoming) {
		return TraceIdPolicy.resolve(incoming, () -> GENERATED);
	}

	@Test // 1
	void keepsValidIncomingId() {
		assertThat(resolve("abc-123_X")).isEqualTo("abc-123_X");
	}

	@ParameterizedTest // 2, 3
	@NullAndEmptySource
	@ValueSource(strings = { "   " })
	void generatesWhenMissing(String incoming) {
		assertThat(resolve(incoming)).isEqualTo(GENERATED);
	}

	@Test // 4
	void acceptsExactly64Characters() {
		String id = "a".repeat(64);
		assertThat(resolve(id)).isEqualTo(id);
	}

	@Test // 5
	void rejects65Characters() {
		assertThat(resolve("a".repeat(65))).isEqualTo(GENERATED);
	}

	@ParameterizedTest // 6
	@ValueSource(strings = { "abc\nINFO giả mạo", "abc\r\n", "abc\t" })
	void rejectsLineBreaksAgainstLogInjection(String incoming) {
		assertThat(resolve(incoming)).isEqualTo(GENERATED);
	}

	@ParameterizedTest // 7
	@ValueSource(strings = { "abc 123", "<script>", "mã-đơn", "a.b", "a/b" })
	void rejectsOtherCharacters(String incoming) {
		assertThat(resolve(incoming)).isEqualTo(GENERATED);
	}

}
