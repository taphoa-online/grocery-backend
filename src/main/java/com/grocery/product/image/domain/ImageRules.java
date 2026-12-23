package com.grocery.product.image.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.product.ProductErrorCode;

import java.util.Map;
import java.util.Optional;

/** Quy tắc ảnh của một sản phẩm. */
public final class ImageRules {

	public static final int MAX_IMAGES = 8;

	private ImageRules() {
	}

	/** @param currentCount số ảnh hiện có, chưa tính ảnh sắp thêm */
	public static Optional<RuleViolation> checkLimit(long currentCount) {
		return currentCount < MAX_IMAGES ? Optional.empty()
				: Optional.of(new RuleViolation(ProductErrorCode.PRODUCT_IMAGE_LIMIT_REACHED, Map.of("max", MAX_IMAGES)));
	}

	/** Ảnh mới đứng cuối. {@code currentMax} là {@code null} khi chưa có ảnh nào. */
	public static int nextSortOrder(Integer currentMax) {
		return currentMax == null ? 0 : currentMax + 1;
	}

}
