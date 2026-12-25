package com.grocery.product.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductSearchTest {

	@Test
	void searchTextFoldsNameAndLowercasesSku() {
		assertThat(ProductSearch.searchText("Đường Phèn", "SP-A1", "12345678")).isEqualTo("duong phen\nsp-a1\n12345678");
	}

	@Test
	void searchTextWithoutBarcode() {
		assertThat(ProductSearch.searchText("Muối", "SP1", null)).isEqualTo("muoi\nsp1");
	}

}
