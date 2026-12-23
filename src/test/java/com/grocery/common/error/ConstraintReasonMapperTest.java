package com.grocery.common.error;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** P1 — plan.md §P1 (13 case) + sizeOf. */
class ConstraintReasonMapperTest {

	private static FieldErrorItem map(String constraint, Map<String, Object> attrs, Integer size) {
		return ConstraintReasonMapper.map(new ConstraintViolationInfo("name", constraint, attrs, size));
	}

	@Nested
	class Map_ {

		@Test // 1
		void notBlankIsRequired() {
			FieldErrorItem item = map("NotBlank", Map.of(), null);
			assertThat(item.field()).isEqualTo("name");
			assertThat(item.reason()).isEqualTo("REQUIRED");
			assertThat(item.params()).isEmpty();
		}

		@ParameterizedTest // 2
		@ValueSource(strings = { "NotNull", "NotEmpty" })
		void notNullAndNotEmptyAreRequired(String constraint) {
			assertThat(map(constraint, Map.of(), null).reason()).isEqualTo("REQUIRED");
		}

		@Test // 3
		void sizeAboveMaxIsTooLong() {
			FieldErrorItem item = map("Size", Map.of("min", 2, "max", 255), 300);
			assertThat(item.reason()).isEqualTo("TOO_LONG");
			assertThat(item.params()).containsExactly(Map.entry("max", 255));
		}

		@Test // 4
		void sizeBelowMinIsTooShort() {
			FieldErrorItem item = map("Size", Map.of("min", 2, "max", 255), 1);
			assertThat(item.reason()).isEqualTo("TOO_SHORT");
			assertThat(item.params()).containsExactly(Map.entry("min", 2));
		}

		@Test // 5
		void sizeWithoutMeasurableValueIsInvalid() {
			FieldErrorItem item = map("Size", Map.of("min", 0, "max", Integer.MAX_VALUE), null);
			assertThat(item.reason()).isEqualTo("INVALID");
			assertThat(item.params()).isEmpty();
		}

		@Test
		void lengthBehavesLikeSize() {
			assertThat(map("Length", Map.of("min", 0, "max", 5), 6).reason()).isEqualTo("TOO_LONG");
		}

		@Test // 6
		void minKeepsLimit() {
			FieldErrorItem item = map("Min", Map.of("value", 1L), null);
			assertThat(item.reason()).isEqualTo("MIN");
			assertThat(item.params()).containsExactly(Map.entry("min", 1L));
		}

		@Test // 7
		void positiveIsMinOne() {
			assertThat(map("Positive", Map.of(), null).params()).containsExactly(Map.entry("min", 1));
			assertThat(map("PositiveOrZero", Map.of(), null).params()).containsExactly(Map.entry("min", 0));
			assertThat(map("PositiveOrZero", Map.of(), null).reason()).isEqualTo("MIN");
		}

		@Test // 8
		void decimalMaxKeepsStringValue() {
			FieldErrorItem item = map("DecimalMax", Map.of("value", "99.5"), null);
			assertThat(item.reason()).isEqualTo("MAX");
			assertThat(item.params()).containsExactly(Map.entry("max", "99.5"));
		}

		@Test
		void digitsIsInvalidFormat() {
			FieldErrorItem item = map("Digits", Map.of("integer", 10, "fraction", 0), null);
			assertThat(item.reason()).isEqualTo("INVALID_FORMAT");
			assertThat(item.params()).isEmpty();
		}

		@Test
		void maxNegativeFamily() {
			assertThat(map("Max", Map.of("value", 10L), null).params()).containsExactly(Map.entry("max", 10L));
			assertThat(map("Negative", Map.of(), null).params()).containsExactly(Map.entry("max", -1));
			assertThat(map("NegativeOrZero", Map.of(), null).params()).containsExactly(Map.entry("max", 0));
			assertThat(map("DecimalMin", Map.of("value", "0.5"), null).params()).containsExactly(Map.entry("min", "0.5"));
		}

		@ParameterizedTest // 9
		@ValueSource(strings = { "Email", "Pattern" })
		void formatConstraintsHideRegex(String constraint) {
			FieldErrorItem item = map(constraint, Map.of("regexp", "^[a-z]+$"), null);
			assertThat(item.reason()).isEqualTo("INVALID_FORMAT");
			assertThat(item.params()).isEmpty();
		}

		@Test
		void typeMismatchIsInvalidType() {
			assertThat(map("typeMismatch", null, null).reason()).isEqualTo("INVALID_TYPE");
		}

		@Test // 10
		void unknownConstraintIsInvalid() {
			assertThat(map("FooBar", Map.of(), null).reason()).isEqualTo("INVALID");
		}

		@ParameterizedTest // 11
		@ValueSource(strings = { "", "  " })
		void blankConstraintNameIsInvalid(String constraint) {
			assertThat(map(constraint, Map.of(), null).reason()).isEqualTo("INVALID");
		}

		@Test // 11
		void nullConstraintNameIsInvalid() {
			assertThat(map(null, Map.of(), null).reason()).isEqualTo("INVALID");
		}

		@Test // 12
		void nullOrIncompleteAttributesDoNotThrow() {
			assertThat(map("Min", null, null).params()).isEmpty();
			assertThat(map("Min", null, null).reason()).isEqualTo("MIN");
			Map<String, Object> noMax = new HashMap<>();
			noMax.put("min", 0);
			assertThat(map("Size", noMax, 10).reason()).isEqualTo("INVALID");
		}

		@Test // 13
		void objectLevelFieldIsKept() {
			FieldErrorItem item = ConstraintReasonMapper.map(
					new ConstraintViolationInfo("createProductRequest", "ValidRange", Map.of(), null));
			assertThat(item.field()).isEqualTo("createProductRequest");
			assertThat(item.message()).isNull();
		}

	}

	@Nested
	class SizeOf {

		@Test
		void measuresCommonTypes() {
			assertThat(ConstraintReasonMapper.sizeOf("abc")).isEqualTo(3);
			assertThat(ConstraintReasonMapper.sizeOf(new StringBuilder("ab"))).isEqualTo(2);
			assertThat(ConstraintReasonMapper.sizeOf(List.of(1, 2))).isEqualTo(2);
			assertThat(ConstraintReasonMapper.sizeOf(Set.of())).isZero();
			assertThat(ConstraintReasonMapper.sizeOf(Map.of("a", 1))).isEqualTo(1);
			assertThat(ConstraintReasonMapper.sizeOf(new int[4])).isEqualTo(4);
			assertThat(ConstraintReasonMapper.sizeOf(new String[0])).isZero();
		}

		@Test
		void unmeasurableIsNull() {
			assertThat(ConstraintReasonMapper.sizeOf(null)).isNull();
			assertThat(ConstraintReasonMapper.sizeOf(42)).isNull();
		}

	}

}
