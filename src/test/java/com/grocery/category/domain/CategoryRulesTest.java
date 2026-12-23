package com.grocery.category.domain;

import com.grocery.category.CategoryErrorCode;
import com.grocery.category.domain.CategoryRules.LimitCheck;
import com.grocery.category.domain.CategoryRules.ParentCheck;
import com.grocery.category.domain.CategoryRules.ParentInfo;
import com.grocery.category.domain.CategoryRules.Placement;
import com.grocery.common.error.RuleViolation;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static com.grocery.category.CategoryErrorCode.CATEGORY_IN_USE;
import static com.grocery.category.CategoryErrorCode.CATEGORY_INVALID_PARENT;
import static com.grocery.category.CategoryErrorCode.CATEGORY_LIMIT_REACHED;
import static com.grocery.category.CategoryErrorCode.CATEGORY_NOT_FOUND;
import static com.grocery.category.CategoryErrorCode.CATEGORY_ORDER_INVALID;
import static com.grocery.category.CategoryErrorCode.CATEGORY_PARENT_NOT_FOUND;
import static com.grocery.category.CategoryErrorCode.CATEGORY_VERSION_CONFLICT;
import static org.assertj.core.api.Assertions.assertThat;

class CategoryRulesTest {

	private static final ParentInfo ROOT_1 = new ParentInfo(1L, null);

	private static final ParentInfo CHILD_7_OF_1 = new ParentInfo(7L, 1L);

	private static Optional<CategoryErrorCode> code(Optional<RuleViolation> v) {
		return v.map(RuleViolation::code).map(CategoryErrorCode.class::cast);
	}

	// ------------------------------------------------------------------ P5 checkParent

	@Nested
	class CheckParent {

		@Test
		void createRoot() {
			assertThat(CategoryRules.checkParent(new ParentCheck(null, false, null, null))).isEmpty();
		}

		@Test
		void createChildUnderRoot() {
			assertThat(CategoryRules.checkParent(new ParentCheck(null, false, 1L, ROOT_1))).isEmpty();
		}

		@Test
		void moveChildToRoot() {
			assertThat(CategoryRules.checkParent(new ParentCheck(7L, false, null, null))).isEmpty();
		}

		@Test
		void childKeepsSameParent() {
			assertThat(CategoryRules.checkParent(new ParentCheck(7L, false, 1L, ROOT_1))).isEmpty();
		}

		@Test
		void rootWithChildrenStaysRoot() {
			assertThat(CategoryRules.checkParent(new ParentCheck(1L, true, null, null))).isEmpty();
		}

		@Test
		void parentNotFound() {
			assertThat(code(CategoryRules.checkParent(new ParentCheck(null, false, 99L, null))))
				.contains(CATEGORY_PARENT_NOT_FOUND);
		}

		@Test
		void parentIsChildWouldBeThirdLevel() {
			assertThat(code(CategoryRules.checkParent(new ParentCheck(null, false, 7L, CHILD_7_OF_1))))
				.contains(CATEGORY_INVALID_PARENT);
		}

		@Test
		void selfAsParent() {
			assertThat(code(CategoryRules.checkParent(new ParentCheck(1L, false, 1L, ROOT_1))))
				.contains(CATEGORY_INVALID_PARENT);
		}

		@Test
		void selfAsParentWhileHavingChildren() {
			assertThat(code(CategoryRules.checkParent(new ParentCheck(1L, true, 1L, ROOT_1))))
				.contains(CATEGORY_INVALID_PARENT);
		}

		@Test
		void categoryWithChildrenCannotBecomeChild() {
			ParentInfo root2 = new ParentInfo(2L, null);
			assertThat(code(CategoryRules.checkParent(new ParentCheck(1L, true, 2L, root2))))
				.contains(CATEGORY_INVALID_PARENT);
		}

	}

	// ------------------------------------------------------------------ P6 checkLimits, nextSortOrder

	@Nested
	class CheckLimits {

		@Test
		void createBelowTotal() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(true, 499, null, null, 0))).isEmpty();
		}

		@Test
		void createAtTotalLimit() {
			Optional<RuleViolation> v = CategoryRules.checkLimits(new LimitCheck(true, 500, null, null, 0));
			assertThat(v).map(RuleViolation::code).contains(CATEGORY_LIMIT_REACHED);
			assertThat(v.orElseThrow().params()).isEqualTo(Map.of("max", 500));
		}

		@Test
		void createChildBelowChildLimit() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(true, 10, null, 1L, 49))).isEmpty();
		}

		@Test
		void createChildAtChildLimit() {
			Optional<RuleViolation> v = CategoryRules.checkLimits(new LimitCheck(true, 10, null, 1L, 50));
			assertThat(v).map(RuleViolation::code).contains(CATEGORY_LIMIT_REACHED);
			assertThat(v.orElseThrow().params()).isEqualTo(Map.of("max", 50));
		}

		@Test
		void moveIntoFullParent() {
			assertThat(code(CategoryRules.checkLimits(new LimitCheck(false, 10, 2L, 1L, 50))))
				.contains(CATEGORY_LIMIT_REACHED);
		}

		@Test
		void updateKeepingParentIgnoresChildLimit() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(false, 10, 1L, 1L, 50))).isEmpty();
		}

		@Test
		void updateIgnoresTotalLimit() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(false, 500, null, null, 0))).isEmpty();
		}

		@Test
		void createRootIgnoresChildCount() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(true, 10, null, null, 50))).isEmpty();
		}

		@Test
		void zeroCounts() {
			assertThat(CategoryRules.checkLimits(new LimitCheck(true, 0, null, 1L, 0))).isEmpty();
		}

		@Test
		void nextSortOrder() {
			assertThat(CategoryRules.nextSortOrder(null)).isZero();
			assertThat(CategoryRules.nextSortOrder(0)).isEqualTo(1);
			assertThat(CategoryRules.nextSortOrder(41)).isEqualTo(42);
		}

	}

	// ------------------------------------------------------------------ P6b placement

	@Nested
	class PlacementRule {

		@Test
		void rootStaysRootKeepsOrder() {
			assertThat(CategoryRules.placement(null, 3, null, 9)).isEqualTo(new Placement(null, 3));
		}

		@Test
		void childKeepsParentKeepsOrder() {
			assertThat(CategoryRules.placement(1L, 2, 1L, 9)).isEqualTo(new Placement(1L, 2));
		}

		@Test
		void parentComparedByValueNotReference() {
			Long a = Long.valueOf(1000L);
			Long b = Long.valueOf(1000L);
			assertThat(CategoryRules.placement(a, 2, b, 9)).isEqualTo(new Placement(1000L, 2));
		}

		@Test
		void childMovesToOtherParentGoesLast() {
			assertThat(CategoryRules.placement(1L, 2, 5L, 4)).isEqualTo(new Placement(5L, 5));
		}

		@Test
		void childBecomesRootGoesLast() {
			assertThat(CategoryRules.placement(1L, 2, null, 7)).isEqualTo(new Placement(null, 8));
		}

		@Test
		void rootBecomesChildGoesLast() {
			assertThat(CategoryRules.placement(null, 0, 1L, 3)).isEqualTo(new Placement(1L, 4));
		}

		@Test
		void emptyTargetLevelStartsAtZero() {
			assertThat(CategoryRules.placement(1L, 2, 5L, null)).isEqualTo(new Placement(5L, 0));
		}

		@Test
		void zeroOrderKept() {
			assertThat(CategoryRules.placement(null, 0, null, null)).isEqualTo(new Placement(null, 0));
		}

	}

	// ------------------------------------------------------------------ P7 các quyết định nhỏ

	@Nested
	class SmallRules {

		@Test
		void versionMatches() {
			assertThat(CategoryRules.checkVersion(3, 3)).isEmpty();
		}

		@Test
		void versionMismatch() {
			assertThat(code(CategoryRules.checkVersion(2, 3))).contains(CATEGORY_VERSION_CONFLICT);
			assertThat(code(CategoryRules.checkVersion(4, 3))).contains(CATEGORY_VERSION_CONFLICT);
		}

		@Test
		void deletableWhenEmpty() {
			assertThat(CategoryRules.checkDeletable(0, 0)).isEmpty();
		}

		@Test
		void notDeletableWithChildren() {
			assertThat(code(CategoryRules.checkDeletable(1, 0))).contains(CATEGORY_IN_USE);
			assertThat(code(CategoryRules.checkDeletable(50, 0))).contains(CATEGORY_IN_USE);
		}

		@Test
		void notDeletableWithProducts() {
			assertThat(code(CategoryRules.checkDeletable(0, 1))).contains(CATEGORY_IN_USE);
			assertThat(code(CategoryRules.checkDeletable(2, 3))).contains(CATEGORY_IN_USE);
		}

		@Test
		void publicVisibility() {
			assertThat(CategoryRules.isPubliclyVisible(true, null)).isTrue();
			assertThat(CategoryRules.isPubliclyVisible(false, null)).isFalse();
			assertThat(CategoryRules.isPubliclyVisible(true, true)).isTrue();
			assertThat(CategoryRules.isPubliclyVisible(true, false)).isFalse();
			assertThat(CategoryRules.isPubliclyVisible(false, true)).isFalse();
		}

		@Test
		void reorderRootLevel() {
			assertThat(CategoryRules.checkReorderParent(null, null)).isEmpty();
		}

		@Test
		void reorderChildrenOfRoot() {
			assertThat(CategoryRules.checkReorderParent(1L, ROOT_1)).isEmpty();
		}

		@Test
		void reorderUnknownParent() {
			assertThat(code(CategoryRules.checkReorderParent(99L, null))).contains(CATEGORY_NOT_FOUND);
		}

		@Test
		void reorderUnderChildIsInvalid() {
			assertThat(code(CategoryRules.checkReorderParent(7L, CHILD_7_OF_1))).contains(CATEGORY_ORDER_INVALID);
		}

	}

}
