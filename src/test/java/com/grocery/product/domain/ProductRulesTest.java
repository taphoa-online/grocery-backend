package com.grocery.product.domain;

import com.grocery.common.error.ErrorCodeSpec;
import com.grocery.common.error.RuleViolation;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static com.grocery.product.ProductErrorCode.PRODUCT_BARCODE_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_CATEGORY_NOT_FOUND;
import static com.grocery.product.ProductErrorCode.PRODUCT_IN_USE;
import static com.grocery.product.ProductErrorCode.PRODUCT_NAME_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_SKU_DUPLICATED;
import static com.grocery.product.ProductErrorCode.PRODUCT_STOCK_CONFLICT;
import static com.grocery.product.ProductErrorCode.PRODUCT_VERSION_CONFLICT;
import static org.assertj.core.api.Assertions.assertThat;

class ProductRulesTest {

	private static Optional<ErrorCodeSpec> code(Optional<RuleViolation> violation) {
		return violation.map(RuleViolation::code);
	}

	@Test
	void categoryMustExist() {
		assertThat(ProductRules.checkCategory(true)).isEmpty();
		assertThat(code(ProductRules.checkCategory(false))).contains(PRODUCT_CATEGORY_NOT_FOUND);
	}

	@Test
	void noDuplicates() {
		assertThat(ProductRules.checkDuplicates(false, false, false)).isEmpty();
	}

	@Test
	void eachDuplicateHasItsOwnCode() {
		assertThat(code(ProductRules.checkDuplicates(true, false, false))).contains(PRODUCT_NAME_DUPLICATED);
		assertThat(code(ProductRules.checkDuplicates(false, true, false))).contains(PRODUCT_SKU_DUPLICATED);
		assertThat(code(ProductRules.checkDuplicates(false, false, true))).contains(PRODUCT_BARCODE_DUPLICATED);
	}

	@Test
	void severalDuplicatesReportNameThenSkuThenBarcode() {
		assertThat(code(ProductRules.checkDuplicates(true, true, true))).contains(PRODUCT_NAME_DUPLICATED);
		assertThat(code(ProductRules.checkDuplicates(false, true, true))).contains(PRODUCT_SKU_DUPLICATED);
	}

	@Test
	void productVersion() {
		assertThat(ProductRules.checkVersion(3, 3)).isEmpty();
		assertThat(code(ProductRules.checkVersion(2, 3))).contains(PRODUCT_VERSION_CONFLICT);
		assertThat(code(ProductRules.checkVersion(4, 3))).contains(PRODUCT_VERSION_CONFLICT);
	}

	@Test
	void stockVersion() {
		assertThat(ProductRules.checkStockVersion(0, 0)).isEmpty();
		assertThat(code(ProductRules.checkStockVersion(0, 1))).contains(PRODUCT_STOCK_CONFLICT);
	}

	@Test
	void orderedProductCannotBeDeleted() {
		assertThat(code(ProductRules.checkDeletable(true))).contains(PRODUCT_IN_USE);
		assertThat(ProductRules.checkDeletable(false)).isEmpty();
	}

}
