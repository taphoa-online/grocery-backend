package com.grocery.category;

import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.CreateCategoryRequest;
import com.grocery.category.dto.ReorderCategoriesRequest;
import com.grocery.category.dto.UpdateCategoryRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * API quản trị danh mục (contracts/categories-admin.md). Nằm dưới {@code /api/admin/**} để tính năng xác
 * thực sau khoá cả nhóm một lần (FR-012). Chỉ nối dây tới {@link CategoryService}.
 */
@RestController
@RequestMapping(CategoryAdminController.BASE)
class CategoryAdminController {

	static final String BASE = "/api/admin/categories";

	private final CategoryService service;

	CategoryAdminController(CategoryService service) {
		this.service = service;
	}

	@GetMapping
	List<AdminCategoryResponse> tree() {
		return service.tree();
	}

	@GetMapping("/{id}")
	AdminCategoryResponse get(@PathVariable long id) {
		return service.get(id);
	}

	@PostMapping
	ResponseEntity<AdminCategoryResponse> create(@Valid @RequestBody CreateCategoryRequest request) {
		AdminCategoryResponse created = service.create(request);
		return ResponseEntity.created(URI.create(BASE + "/" + created.id())).body(created);
	}

	/** {@code /order} là đường dẫn cố định nên Spring ưu tiên hơn {@code /{id}}; không cần regex cho id. */
	@PutMapping("/order")
	ResponseEntity<Void> reorder(@Valid @RequestBody ReorderCategoriesRequest request) {
		service.reorder(request);
		return ResponseEntity.noContent().build();
	}

	@PutMapping("/{id}")
	AdminCategoryResponse update(@PathVariable long id, @Valid @RequestBody UpdateCategoryRequest request) {
		return service.update(id, request);
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@PathVariable long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}

}
