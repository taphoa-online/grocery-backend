package com.grocery.common.text;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlugsTest {

	private static final String SLUG_PATTERN = "^[a-z0-9]+(-[a-z0-9]+)*$";

	@Nested
	class Slugify {

		@ParameterizedTest
		@CsvSource(delimiter = '|', textBlock = """
				Đồ uống          | do-uong
				Bánh kẹo & Snack | banh-keo-snack
				Rau – Củ 🥬      | rau-cu
				Nước ngọt 7Up    | nuoc-ngot-7up
				ĐẶC SẢN          | dac-san
				Ưu đãi           | uu-dai
				--Gia vị!!       | gia-vi
				Sữa   ///  bơ    | sua-bo
				""")
		void convertsVietnameseNames(String name, String expected) {
			assertThat(Slugs.slugify(name, "danh-muc")).isEqualTo(expected);
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = { "🥬🥕", "   ", "!!!" })
		void fallsBackWhenNothingUsable(String name) {
			assertThat(Slugs.slugify(name, "danh-muc")).isEqualTo("danh-muc");
		}

		@Test
		void fallbackIsChosenByCaller() {
			assertThat(Slugs.slugify("🥬", "san-pham")).isEqualTo("san-pham");
			assertThat(Slugs.slugify("Đường", "san-pham")).isEqualTo("duong");
		}

		@Test
		void twoHundredCharacterNameStaysWithinBaseLength() {
			assertThat(Slugs.slugify("a".repeat(200), "san-pham")).hasSize(Slugs.BASE_MAX_LENGTH);
		}

		@Test
		void longNameIsCutWithoutTrailingDash() {
			String name = "Bánh ".repeat(20); // 100 ký tự → "banh-banh-…"
			String slug = Slugs.slugify(name, "danh-muc");
			assertThat(slug).hasSizeLessThanOrEqualTo(Slugs.BASE_MAX_LENGTH).doesNotEndWith("-").matches(SLUG_PATTERN);
		}

		@Test
		void resultAlwaysMatchesPattern() {
			for (String name : new String[] { "Đồ uống", "A_B.C", "x--y", "Ğ ş ç", "123", "Café Ñ" }) {
				assertThat(Slugs.slugify(name, "danh-muc")).as(name).matches(SLUG_PATTERN);
			}
		}

	}

	@Nested
	class Allocate {

		@Test
		void freeBaseIsUsedAsIs() {
			assertThat(Slugs.allocate("do-uong", Set.of())).isEqualTo("do-uong");
		}

		@Test
		void takenBaseGetsSuffixTwo() {
			assertThat(Slugs.allocate("do-uong", Set.of("do-uong"))).isEqualTo("do-uong-2");
		}

		@Test
		void picksNextFreeSuffix() {
			assertThat(Slugs.allocate("do-uong", Set.of("do-uong", "do-uong-2"))).isEqualTo("do-uong-3");
		}

		@Test
		void fillsGaps() {
			assertThat(Slugs.allocate("do-uong", Set.of("do-uong", "do-uong-3"))).isEqualTo("do-uong-2");
		}

		@Test
		void baseFreeEvenIfSuffixedTaken() {
			assertThat(Slugs.allocate("do-uong", Set.of("do-uong-2"))).isEqualTo("do-uong");
		}

		@Test
		void nullTakenMeansFree() {
			assertThat(Slugs.allocate("gia-vi", null)).isEqualTo("gia-vi");
		}

		@Test
		void unrelatedSlugsDoNotMatter() {
			assertThat(Slugs.allocate("gia-vi", Set.of("gia-vi-x", "gia-vix", "gia"))).isEqualTo("gia-vi");
		}

		@Test
		void resultStaysWithinMaxLength() {
			String base = "a".repeat(Slugs.BASE_MAX_LENGTH);
			assertThat(Slugs.allocate(base, Set.of(base))).hasSizeLessThanOrEqualTo(Slugs.MAX_LENGTH);
		}

	}

}
