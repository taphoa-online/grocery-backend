package com.grocery.product.image.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.product.ProductErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Map;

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

}
