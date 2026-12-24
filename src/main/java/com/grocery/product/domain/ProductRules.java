package com.grocery.product.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.product.ProductErrorCode;

import java.util.Optional;

import static com.grocery.product.ProductErrorCode.PRODUCT_BARCODE_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_CATEGORY_NOT_FOUND;
import static com.grocery.product.ProductErrorCode.PRODUCT_IN_USE;
import static com.grocery.product.ProductErrorCode.PRODUCT_NAME_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_SKU_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_STOCK_CONFLICT;
import static com.grocery.product.ProductErrorCode.PRODUCT_VERSION_CONFLICT;

/** Quy tắc nghiệp vụ của sản phẩm. Service gọi các hàm này rồi chỉ ném lỗi khi có vi phạm. */
public final class ProductRules {

	private ProductRules() {
	}

	public static Optional<RuleViolation> checkCategory(boolean categoryExists) {
		return violationIf(!categoryExists, PRODUCT_CATEGORY_NOT_FOUND);
	}

	/** Trùng nhiều trường cùng lúc thì báo theo thứ tự hợp đồng: tên → SKU → mã vạch. */
	public static Optional<RuleViolation> checkDuplicates(boolean nameTaken, boolean skuTaken, boolean barcodeTaken) {
		return violationIf(nameTaken, PRODUCT_NAME_DUPLICATED)
			.or(() -> violationIf(skuTaken, PRODUCT_SKU_DUPLICATED))
			.or(() -> violationIf(barcodeTaken, PRODUCT_BARCODE_DUPLICATED));
	}

	public static Optional<RuleViolation> checkVersion(long expected, long actual) {
		return violationIf(expected != actual, PRODUCT_VERSION_CONFLICT);
	}

	public static Optional<RuleViolation> checkStockVersion(long expected, long actual) {
		return violationIf(expected != actual, PRODUCT_STOCK_CONFLICT);
	}

	/** Đơn cũ phải còn trỏ tới được sản phẩm nên sản phẩm đã có đơn chỉ được ẩn. */
	public static Optional<RuleViolation> checkDeletable(boolean ordered) {
		return violationIf(ordered, PRODUCT_IN_USE);
	}

	private static Optional<RuleViolation> violationIf(boolean condition, ProductErrorCode code) {
		return condition ? Optional.of(RuleViolation.of(code)) : Optional.empty();
	}

}
