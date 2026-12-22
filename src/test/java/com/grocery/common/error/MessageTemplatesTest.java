package com.grocery.common.error;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** P2 — plan.md §P2 (8 case). */
class MessageTemplatesTest {

	@Test // 1
	void fillsNamedPlaceholder() {
		assertThat(MessageTemplates.fill("Không quá {max} ký tự", Map.of("max", 255))).isEqualTo("Không quá 255 ký tự");
	}

	@Test // 2
	void fillsSeveralPlaceholders() {
		assertThat(MessageTemplates.fill("Từ {min} đến {max}", Map.of("min", 1, "max", 9))).isEqualTo("Từ 1 đến 9");
	}

	@Test // 3
	void fillsRepeatedPlaceholder() {
		assertThat(MessageTemplates.fill("{x}-{x}", Map.of("x", "a"))).isEqualTo("a-a");
	}

	@Test // 4
	void keepsUnknownPlaceholder() {
		assertThat(MessageTemplates.fill("Không quá {max} ký tự", Map.of("min", 1))).isEqualTo("Không quá {max} ký tự");
	}

	@Test // 5
	void nullTemplateIsEmpty() {
		assertThat(MessageTemplates.fill(null, Map.of("a", 1))).isEmpty();
	}

	@Test // 6
	void nullOrEmptyParamsReturnTemplate() {
		assertThat(MessageTemplates.fill("Giá {min}", null)).isEqualTo("Giá {min}");
		assertThat(MessageTemplates.fill("Giá {min}", Map.of())).isEqualTo("Giá {min}");
	}

	@Test // 7
	void insertsSpecialCharactersLiterallyWithoutNesting() {
		Map<String, Object> params = Map.of("a", "$1 \\ {b}", "b", "KHÔNG");
		assertThat(MessageTemplates.fill("[{a}]", params)).isEqualTo("[$1 \\ {b}]");
	}

	@Test // 7
	void nullValueBecomesTextNull() {
		Map<String, Object> params = new HashMap<>();
		params.put("a", null);
		assertThat(MessageTemplates.fill("{a}", params)).isEqualTo("null");
	}

	@Test // 8
	void keepsSingleQuotesAndUnclosedBraces() {
		assertThat(MessageTemplates.fill("Mã 'SP' {max", Map.of("max", 1))).isEqualTo("Mã 'SP' {max");
		assertThat(MessageTemplates.fill("{} và { x }", Map.of("x", 1))).isEqualTo("{} và { x }");
	}

}
