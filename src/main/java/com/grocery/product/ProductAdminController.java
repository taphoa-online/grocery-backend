package com.grocery.product;

import com.grocery.common.web.PageResponse;
import com.grocery.product.dto.AdminProductListItem;
import com.grocery.product.dto.AdminProductResponse;
import com.grocery.product.dto.CreateProductRequest;
import com.grocery.product.dto.ProductFilter;
import com.grocery.product.dto.UpdateProductRequest;
import com.grocery.product.dto.UpdateStockRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** API quản trị sản phẩm (docs/api/products.md). Chỉ nối dây tới {@link ProductService}. */
@RestController
@RequestMapping(ProductAdminController.BASE)
class ProductAdminController {

	static final String BASE = "/api/admin/products";

	private final ProductService service;

	ProductAdminController(ProductService service) {
		this.service = service;
	}

	@GetMapping
	PageResponse<AdminProductListItem> list(
			@RequestParam(defaultValue = "1") @Min(1) @Max(PageResponse.MAX_PAGE) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size,
			@RequestParam(required = false) Long categoryId, @RequestParam(required = false) Boolean visible,
			@RequestParam(required = false) @Size(max = 100) String q) {
		return service.list(new ProductFilter(categoryId, visible, q), page, size);
	}

	@GetMapping("/{id}")
	AdminProductResponse get(@PathVariable long id) {
		return service.get(id);
	}

	@PostMapping
	ResponseEntity<AdminProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
		AdminProductResponse created = service.create(request);
		return ResponseEntity.created(URI.create(BASE + "/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	AdminProductResponse update(@PathVariable long id, @Valid @RequestBody UpdateProductRequest request) {
		return service.update(id, request);
	}

	@PutMapping("/{id}/stock")
	AdminProductResponse updateStock(@PathVariable long id, @Valid @RequestBody UpdateStockRequest request) {
		return service.updateStock(id, request);
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@PathVariable long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}

}
