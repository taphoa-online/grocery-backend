package com.grocery.product.image;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class ImageStorePropertiesTest {

	@Test
	void toStringNeverShowsKeys() {
		String text = new ImageStoreProperties(URI.create("http://kho:9000"), "us-east-1", "khoa-truy-cap", "khoa-bi-mat",
				"product-images")
			.toString();

		assertThat(text).contains("http://kho:9000", "product-images").doesNotContain("khoa-truy-cap", "khoa-bi-mat");
	}

}
