package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderSearchTest {

	@Test
	void containsCodePhoneAndNameWithoutAccents() {
		assertThat(OrderSearch.text(new OrderCode("DH7K2M9QXW"), "0901234567", "Nguyễn Thị Đào"))
			.isEqualTo("dh7k2m9qxw\n0901234567\nnguyen thi dao");
	}

	@Test
	void phoneCanBeTypedInAnyStyle() {
		assertThat(OrderSearch.pattern("+84 90 123 4567")).isEqualTo("%0901234567%");
		assertThat(OrderSearch.pattern("090.123.4567")).isEqualTo("%0901234567%");
	}

	@Test
	void otherKeywordsAreSearchedAsTyped() {
		assertThat(OrderSearch.pattern(" DH7K2M ")).isEqualTo("%dh7k2m%");
		assertThat(OrderSearch.pattern("Thị Đào")).isEqualTo("%thi dao%");
		assertThat(OrderSearch.pattern("4567")).as("4 số cuối").isEqualTo("%4567%");
		assertThat(OrderSearch.pattern("  ")).isNull();
		assertThat(OrderSearch.pattern(null)).isNull();
	}

}
