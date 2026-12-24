package com.grocery.order.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderSearchTest {

	@Test
	void containsCodePhoneAndNameWithoutAccents() {
		assertThat(OrderSearch.text(new OrderCode("DH7K2M9QXW"), "0901234567", "Nguyễn Thị Đào"))
			.isEqualTo("dh7k2m9qxw\n0901234567\nnguyen thi dao");
	}

}
