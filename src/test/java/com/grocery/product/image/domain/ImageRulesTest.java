package com.grocery.product.image.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.product.ProductErrorCode;
import com.grocery.product.image.domain.ImageRules.OrphanPlan;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ImageRulesTest {

	@Test
	void eighthImageIsAllowedNinthIsNot() {
		assertThat(ImageRules.checkLimit(0)).isEmpty();
		assertThat(ImageRules.checkLimit(7)).isEmpty();
		assertThat(ImageRules.checkLimit(8))
			.contains(new RuleViolation(ProductErrorCode.PRODUCT_IMAGE_LIMIT_REACHED, Map.of("max", 8)));
		assertThat(ImageRules.checkLimit(9)).isPresent();
	}

	@Test
	void newImageGoesLast() {
		assertThat(ImageRules.nextSortOrder(null)).isZero();
		assertThat(ImageRules.nextSortOrder(0)).isEqualTo(1);
		assertThat(ImageRules.nextSortOrder(5)).isEqualTo(6);
	}

	@Nested
	class SelectOrphans {

		static final Instant NOW = Instant.parse("2026-12-23T08:00:00Z");

		static final Instant OLD = NOW.minus(Duration.ofHours(25));

		static String name(int i) {
			return ImageFiles.fileName(new UUID(0, i), ImageFiles.ImageType.JPEG);
		}

		static List<StoredFile> files(int from, int to) {
			return IntStream.range(from, to).mapToObj(i -> new StoredFile(name(i), OLD)).toList();
		}

		static Set<String> names(int from, int to) {
			return IntStream.range(from, to).mapToObj(SelectOrphans::name).collect(Collectors.toSet());
		}

		@Test
		void onlyUnknownFilesAreSelected() {
			OrphanPlan plan = ImageRules.selectOrphans(files(0, 3), names(0, 2), NOW);

			assertThat(plan).isEqualTo(new OrphanPlan(List.of(name(2)), 1, false));
		}

		@Test
		void fileMustBeOlderThanOneDay() {
			Instant exactly = NOW.minus(Duration.ofHours(24));

			assertThat(ImageRules.selectOrphans(List.of(new StoredFile(name(1), exactly)), Set.of(), NOW).toDelete())
				.isEmpty();
			assertThat(ImageRules.selectOrphans(List.of(new StoredFile(name(1), exactly.minusMillis(1))), Set.of(), NOW)
				.toDelete()).containsExactly(name(1));
		}

		@Test
		void foreignFilesAreNeverTouched() {
			assertThat(ImageRules.selectOrphans(List.of(new StoredFile("sao-luu.zip", OLD)), Set.of(), NOW).found())
				.isZero();
		}

		@Test
		void emptyStore() {
			assertThat(ImageRules.selectOrphans(List.of(), names(0, 5), NOW))
				.isEqualTo(new OrphanPlan(List.of(), 0, false));
		}

		@Test
		void brakeNeedsBothThresholds() {
			// 100 tệp, tất cả đều thừa: chưa vượt ngưỡng số lượng
			assertThat(ImageRules.selectOrphans(files(0, 100), Set.of(), NOW).toDelete()).hasSize(100);
			// 101 / 505 = đúng 20%: chưa vượt ngưỡng tỉ lệ
			assertThat(ImageRules.selectOrphans(files(0, 505), names(101, 505), NOW).toDelete()).hasSize(101);
			// 101 / 504 > 20%: dừng
			assertThat(ImageRules.selectOrphans(files(0, 504), names(101, 504), NOW))
				.isEqualTo(new OrphanPlan(List.of(), 101, true));
		}

	}

}
