package com.grocery.category.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.text.Normalizer;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryNamesTest {

	/** "Đồ uống" ở dạng tổ hợp (NFD) — như khi gõ trên một số bàn phím macOS/iOS. */
	private static final String DO_UONG_NFD = Normalizer.normalize("Đồ uống", Normalizer.Form.NFD);

	@Nested
	class Normalize {

		@Test
		void trimsAndCollapsesSpaces() {
			assertThat(CategoryNames.normalize("  Đồ   uống ")).isEqualTo("Đồ uống");
		}

		@Test
		void collapsesTabsNewlinesAndNbsp() {
			assertThat(CategoryNames.normalize("Rau\tcủ\nquả")).isEqualTo("Rau củ quả");
			assertThat(CategoryNames.normalize("\u00A0Gia vị\u00A0")).isEqualTo("Gia vị");
		}

		@Test
		void convertsToNfc() {
			assertThat(DO_UONG_NFD).isNotEqualTo("Đồ uống");
			assertThat(CategoryNames.normalize(DO_UONG_NFD)).isEqualTo("Đồ uống");
		}

		@Test
		void keepsEmojiAndCase() {
			assertThat(CategoryNames.normalize("Rau – Củ 🥬")).isEqualTo("Rau – Củ 🥬");
		}

		@Test
		void nullStaysNull() {
			assertThat(CategoryNames.normalize(null)).isNull();
		}

		@Test
		void emptyAndBlankBecomeEmpty() {
			assertThat(CategoryNames.normalize("")).isEmpty();
			assertThat(CategoryNames.normalize("   \t ")).isEmpty();
		}

		@Test
		void doesNotTruncateLongNames() {
			String hundred = "a".repeat(100);
			assertThat(CategoryNames.normalize(hundred)).isEqualTo(hundred);
			assertThat(CategoryNames.normalize("b".repeat(150))).hasSize(150);
		}

	}

	@Nested
	class NormalizeDescription {

		@Test
		void trimsAndConvertsToNfcButKeepsInnerLineBreaks() {
			String nfd = Normalizer.normalize("Nước ngọt\nvà bia", Normalizer.Form.NFD);
			assertThat(CategoryNames.normalizeDescription("  " + nfd + "  ")).isEqualTo("Nước ngọt\nvà bia");
		}

		@Test
		void nullEmptyAndBlankBecomeNull() {
			assertThat(CategoryNames.normalizeDescription(null)).isNull();
			assertThat(CategoryNames.normalizeDescription("")).isNull();
			assertThat(CategoryNames.normalizeDescription(" \t\n\u00A0")).isNull();
		}

	}

	@Nested
	class Key {

		@Test
		void ignoresCaseAndExtraSpaces() {
			String expected = "đồ uống";
			assertThat(CategoryNames.key("ĐỒ UỐNG")).isEqualTo(expected);
			assertThat(CategoryNames.key("đồ uống")).isEqualTo(expected);
			assertThat(CategoryNames.key(" Đồ  Uống ")).isEqualTo(expected);
		}

		@Test
		void nfcAndNfdGiveSameKey() {
			assertThat(CategoryNames.key(DO_UONG_NFD)).isEqualTo(CategoryNames.key("Đồ uống"));
		}

		@Test
		void keepsDiacritics() {
			assertThat(CategoryNames.key("Đồ uống")).isNotEqualTo(CategoryNames.key("Do uong"));
		}

		@Test
		void nullAndEmpty() {
			assertThat(CategoryNames.key(null)).isNull();
			assertThat(CategoryNames.key("")).isEmpty();
		}

		@Test
		void independentOfDefaultLocale() {
			// Locale Thổ Nhĩ Kỳ đổi "I" thành "ı"; khoá phải dùng Locale.ROOT.
			assertThat(CategoryNames.key("I")).isEqualTo("i");
		}

		@Test
		void lowercaseCanBeLongerThanName() {
			// 'İ' (U+0130) thành "i̇" (2 ký tự) → cột name_key rộng hơn name (data-model §1, analyze M1).
			String name = "İ".repeat(100);
			assertThat(CategoryNames.key(name)).hasSizeGreaterThan(100).hasSizeLessThanOrEqualTo(255);
		}

	}

}
