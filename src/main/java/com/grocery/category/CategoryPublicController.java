package com.grocery.category;

import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API công khai cho storefront (contracts/categories-public.md): chỉ danh mục đang hiển thị, không lộ trường
 * nội bộ. Chỉ nối dây tới {@link CategoryService}.
 */
@RestController
@RequestMapping("/api/categories")
class CategoryPublicController {

	private final CategoryService service;

	CategoryPublicController(CategoryService service) {
		this.service = service;
	}

	@GetMapping
	List<PublicCategoryResponse> tree() {
		return service.publicTree();
	}

	@GetMapping("/{slug}")
	PublicCategoryDetailResponse bySlug(@PathVariable String slug) {
		return service.publicBySlug(slug);
	}

}
