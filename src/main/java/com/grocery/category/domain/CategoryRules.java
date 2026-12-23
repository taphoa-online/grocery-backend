package com.grocery.category.domain;

import com.grocery.common.error.RuleViolation;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static com.grocery.category.CategoryErrorCode.CATEGORY_IN_USE;
import static com.grocery.category.CategoryErrorCode.CATEGORY_INVALID_PARENT;
import static com.grocery.category.CategoryErrorCode.CATEGORY_LIMIT_REACHED;
import static com.grocery.category.CategoryErrorCode.CATEGORY_NOT_FOUND;
import static com.grocery.category.CategoryErrorCode.CATEGORY_ORDER_INVALID;
import static com.grocery.category.CategoryErrorCode.CATEGORY_PARENT_NOT_FOUND;
import static com.grocery.category.CategoryErrorCode.CATEGORY_VERSION_CONFLICT;

/**
 * Quy tắc nghiệp vụ của danh mục (P5, P6, P6b, P7). Service luôn gọi các hàm này rồi chỉ ném lỗi khi có vi
 * phạm — không tự rẽ nhánh nghiệp vụ (constitution I).
 */
public final class CategoryRules {

	/** Tổng số danh mục tối đa (FR-005c). */
	public static final int MAX_TOTAL = 500;

	/** Số danh mục con tối đa của một danh mục gốc (FR-005c). */
	public static final int MAX_CHILDREN = 50;

	private CategoryRules() {
	}

	/** Thông tin tối thiểu của danh mục cha được chọn. {@code parentId != null} nghĩa là nó là danh mục con. */
	public record ParentInfo(long id, Long parentId) {
	}

	/**
	 * @param selfId            {@code null} khi tạo mới
	 * @param selfHasChildren   danh mục đang sửa có con hay không
	 * @param requestedParentId cha muốn đặt; {@code null} = danh mục gốc
	 * @param parent            cha tìm được theo {@code requestedParentId}; {@code null} nếu không tìm thấy
	 */
	public record ParentCheck(Long selfId, boolean selfHasChildren, Long requestedParentId, ParentInfo parent) {
	}

	/**
	 * @param isNew              đang tạo mới (không phải sửa)
	 * @param totalCount         tổng số danh mục hiện có
	 * @param currentParentId    cha hiện tại (khi sửa); {@code null} khi tạo hoặc đang là gốc
	 * @param targetParentId     cha đích; {@code null} = gốc
	 * @param childCountOfTarget số con hiện có của cha đích
	 */
	public record LimitCheck(boolean isNew, long totalCount, Long currentParentId, Long targetParentId,
			long childCountOfTarget) {
	}

	/** Vị trí của danh mục sau khi sửa. */
	public record Placement(Long parentId, int sortOrder) {
	}

	/** P5 — cha hợp lệ: tối đa 2 cấp, không tự làm cha, cha tồn tại, danh mục có con không thành con. */
	public static Optional<RuleViolation> checkParent(ParentCheck in) {
		Long requested = in.requestedParentId();
		if (requested == null) {
			return Optional.empty();
		}
		if (requested.equals(in.selfId())) {
			return violation(CATEGORY_INVALID_PARENT);
		}
		if (in.parent() == null) {
			return violation(CATEGORY_PARENT_NOT_FOUND);
		}
		if (in.parent().parentId() != null || in.selfHasChildren()) {
			return violation(CATEGORY_INVALID_PARENT);
		}
		return Optional.empty();
	}

	/** P6 — giới hạn tổng (chỉ khi tạo) và số con (khi tạo con hoặc chuyển sang cha khác). */
	public static Optional<RuleViolation> checkLimits(LimitCheck in) {
		if (in.isNew() && in.totalCount() >= MAX_TOTAL) {
			return limit(MAX_TOTAL);
		}
		boolean joiningParent = in.targetParentId() != null
				&& (in.isNew() || !Objects.equals(in.currentParentId(), in.targetParentId()));
		if (joiningParent && in.childCountOfTarget() >= MAX_CHILDREN) {
			return limit(MAX_CHILDREN);
		}
		return Optional.empty();
	}

	/** Thứ tự cho phần tử mới ở cuối cấp: cấp rỗng → 0. */
	public static int nextSortOrder(Integer maxInLevel) {
		return maxInLevel == null ? 0 : maxInLevel + 1;
	}

	/** P6b — giữ nguyên vị trí nếu không đổi cha; đổi cha thì đứng cuối cấp mới (FR-005a). */
	public static Placement placement(Long currentParentId, int currentSortOrder, Long requestedParentId,
			Integer maxSortOrderOfRequestedLevel) {
		if (Objects.equals(currentParentId, requestedParentId)) {
			return new Placement(currentParentId, currentSortOrder);
		}
		return new Placement(requestedParentId, nextSortOrder(maxSortOrderOfRequestedLevel));
	}

	/** P7 — {@code version} gửi lên phải bằng bản hiện tại (FR-011). */
	public static Optional<RuleViolation> checkVersion(long expected, long actual) {
		return expected == actual ? Optional.empty() : violation(CATEGORY_VERSION_CONFLICT);
	}

	/** P7 — chỉ xoá được danh mục không còn con và không còn sản phẩm, kể cả sản phẩm ẩn (FR-015). */
	public static Optional<RuleViolation> checkDeletable(long childCount, long productCount) {
		return childCount == 0 && productCount == 0 ? Optional.empty() : violation(CATEGORY_IN_USE);
	}

	/**
	 * P7 — hiển thị với khách khi chính nó hiện và (nếu là con) cha cũng hiện (FR-005b).
	 *
	 * @param parentVisible {@code null} nếu là danh mục gốc
	 */
	public static boolean isPubliclyVisible(boolean visible, Boolean parentVisible) {
		return visible && (parentVisible == null || parentVisible);
	}

	/** P7 — cha khi sắp xếp: {@code null} = sắp gốc; phải tồn tại và là danh mục gốc. */
	public static Optional<RuleViolation> checkReorderParent(Long requestedParentId, ParentInfo parent) {
		if (requestedParentId == null) {
			return Optional.empty();
		}
		if (parent == null) {
			return violation(CATEGORY_NOT_FOUND);
		}
		return parent.parentId() == null ? Optional.empty() : violation(CATEGORY_ORDER_INVALID);
	}

	private static Optional<RuleViolation> violation(com.grocery.category.CategoryErrorCode code) {
		return Optional.of(RuleViolation.of(code));
	}

	private static Optional<RuleViolation> limit(int max) {
		return Optional.of(new RuleViolation(CATEGORY_LIMIT_REACHED, Map.of("max", max)));
	}

}
