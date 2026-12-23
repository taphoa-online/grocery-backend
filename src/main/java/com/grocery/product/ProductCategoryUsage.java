package com.grocery.product;

import com.grocery.category.CategoryUsage;
import org.springframework.stereotype.Component;

/** Báo cho tính năng danh mục biết danh mục còn sản phẩm hay không. */
@Component
class ProductCategoryUsage implements CategoryUsage {

	private final ProductRepository products;

	ProductCategoryUsage(ProductRepository products) {
		this.products = products;
	}

	@Override
	public long countProducts(long categoryId) {
		return products.countByCategoryId(categoryId);
	}

}
