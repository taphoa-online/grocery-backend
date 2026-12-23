package com.grocery.product;

import com.grocery.common.web.PageResponse;
import com.grocery.product.dto.PublicProductDetailResponse;
import com.grocery.product.dto.PublicProductListItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API công khai cho storefront (docs/api/products.md): chỉ sản phẩm khách được thấy, không lộ trường nội bộ.
 * Chỉ nối dây tới {@link ProductService}.
 */
@RestController
class ProductPublicController {

	private final ProductService service;

	ProductPublicController(ProductService service) {
		this.service = service;
	}

	@GetMapping("/api/categories/{slug}/products")
	PageResponse<PublicProductListItem> byCategory(@PathVariable String slug,
			@RequestParam(defaultValue = "1") @Min(1) @Max(PageResponse.MAX_PAGE) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
		return service.publicList(slug, page, size);
	}

	@GetMapping("/api/products/{slug}")
	PublicProductDetailResponse bySlug(@PathVariable String slug) {
		return service.publicBySlug(slug);
	}

}
