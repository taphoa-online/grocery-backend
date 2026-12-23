package com.grocery.common.text;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.text.Normalizer;

import static org.assertj.core.api.Assertions.assertThat;

class TextsTest {

	/** "Đồ uống" ở dạng tổ hợp (NFD) — như khi gõ trên một số bàn phím macOS/iOS. */
	private static final String DO_UONG_NFD = Normalizer.normalize("Đồ uống", Normalizer.Form.NFD);

	@Nested
	class Normalize {

		@Test
		void trimsAndCollapsesSpaces() {
			assertThat(Texts.normalize("  Đồ   uống ")).isEqualTo("Đồ uống");
		}

		@Test
		void collapsesTabsNewlinesAndNbsp() {
			assertThat(Texts.normalize("Rau\tcủ\nquả")).isEqualTo("Rau củ quả");
			assertThat(Texts.normalize("\u00A0Gia vị\u00A0")).isEqualTo("Gia vị");
		}

		@Test
		void convertsToNfc() {
			assertThat(DO_UONG_NFD).isNotEqualTo("Đồ uống");
			assertThat(Texts.normalize(DO_UONG_NFD)).isEqualTo("Đồ uống");
		}

		@Test
		void keepsEmojiAndCase() {
			assertThat(Texts.normalize("Rau – Củ 🥬")).isEqualTo("Rau – Củ 🥬");
		}

		@Test
		void nullStaysNull() {
			assertThat(Texts.normalize(null)).isNull();
		}

		@Test
		void emptyAndBlankBecomeEmpty() {
			assertThat(Texts.normalize("")).isEmpty();
			assertThat(Texts.normalize("   \t ")).isEmpty();
		}

		@Test
		void doesNotTruncateLongNames() {
			String hundred = "a".repeat(100);
			assertThat(Texts.normalize(hundred)).isEqualTo(hundred);
			assertThat(Texts.normalize("b".repeat(150))).hasSize(150);
		}

	}

	@Nested
	class NormalizeToNull {

		@Test
		void normalizesLikeNormalize() {
			assertThat(Texts.normalizeToNull("  Coca   Cola ")).isEqualTo("Coca Cola");
		}

		@Test
		void nullEmptyAndBlankBecomeNull() {
			assertThat(Texts.normalizeToNull(null)).isNull();
			assertThat(Texts.normalizeToNull("")).isNull();
			assertThat(Texts.normalizeToNull(" \t\u00A0")).isNull();
		}

	}

	@Nested
	class NormalizeMultiline {

		@Test
		void trimsAndConvertsToNfcButKeepsInnerLineBreaks() {
			String nfd = Normalizer.normalize("Nước ngọt\nvà bia", Normalizer.Form.NFD);
			assertThat(Texts.normalizeMultiline("  " + nfd + "  ")).isEqualTo("Nước ngọt\nvà bia");
		}

		@Test
		void nullEmptyAndBlankBecomeNull() {
			assertThat(Texts.normalizeMultiline(null)).isNull();
			assertThat(Texts.normalizeMultiline("")).isNull();
			assertThat(Texts.normalizeMultiline(" \t\n\u00A0")).isNull();
		}

	}

	@Nested
	class Key {

		@Test
		void ignoresCaseAndExtraSpaces() {
			String expected = "đồ uống";
			assertThat(Texts.key("ĐỒ UỐNG")).isEqualTo(expected);
			assertThat(Texts.key("đồ uống")).isEqualTo(expected);
			assertThat(Texts.key(" Đồ  Uống ")).isEqualTo(expected);
		}

		@Test
		void nfcAndNfdGiveSameKey() {
			assertThat(Texts.key(DO_UONG_NFD)).isEqualTo(Texts.key("Đồ uống"));
		}

		@Test
		void keepsDiacritics() {
			assertThat(Texts.key("Đồ uống")).isNotEqualTo(Texts.key("Do uong"));
		}

		@Test
		void nullAndEmpty() {
			assertThat(Texts.key(null)).isNull();
			assertThat(Texts.key("")).isEmpty();
		}

		@Test
		void independentOfDefaultLocale() {
			// Locale Thổ Nhĩ Kỳ đổi "I" thành "ı"; khoá phải dùng Locale.ROOT.
			assertThat(Texts.key("I")).isEqualTo("i");
		}

		@Test
		void lowercaseCanBeLongerThanName() {
			// 'İ' (U+0130) thành "i̇" (2 ký tự) → cột name_key rộng hơn name (data-model §1, analyze M1).
			String name = "İ".repeat(100);
			assertThat(Texts.key(name)).hasSizeGreaterThan(100).hasSizeLessThanOrEqualTo(255);
		}

	}

	@Nested
	class Fold {

		@Test
		void dropsDiacriticsAndCase() {
			assertThat(Texts.fold("Đường Phèn ĐẶC sản")).isEqualTo("duong phen dac san");
			assertThat(Texts.fold(DO_UONG_NFD)).isEqualTo("do uong");
		}

		@Test
		void keepsSpacesDigitsAndSymbols() {
			assertThat(Texts.fold("7Up  50%_\\")).isEqualTo("7up  50%_\\");
		}

		@Test
		void nullAndEmpty() {
			assertThat(Texts.fold(null)).isNull();
			assertThat(Texts.fold("")).isEmpty();
		}

	}

}
