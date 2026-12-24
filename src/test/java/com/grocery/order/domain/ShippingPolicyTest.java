package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShippingPolicyTest {

	private static final ShippingPolicy POLICY = new ShippingPolicy(20_000, 300_000L);

	@Test
	void freeExactlyFromTheThreshold() {
		assertThat(POLICY.feeOf(1)).isEqualTo(20_000);
		assertThat(POLICY.feeOf(299_999)).isEqualTo(20_000);
		assertThat(POLICY.feeOf(300_000)).isZero();
		assertThat(POLICY.feeOf(300_001)).isZero();
	}

	@Test
	void neverFreeWithoutThreshold() {
		assertThat(new ShippingPolicy(20_000, null).feeOf(Long.MAX_VALUE)).isEqualTo(20_000);
	}

	@Test
	void zeroFeeOrZeroThresholdMeansAlwaysFree() {
		assertThat(new ShippingPolicy(0, null).feeOf(1)).isZero();
		assertThat(new ShippingPolicy(20_000, 0L).feeOf(1)).isZero();
	}

	@Test
	void negativeConfigurationIsRejected() {
		assertThatThrownBy(() -> new ShippingPolicy(-1, null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new ShippingPolicy(0, -1L)).isInstanceOf(IllegalArgumentException.class);
	}

}
