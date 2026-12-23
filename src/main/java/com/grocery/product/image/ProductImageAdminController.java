package com.grocery.product.image;

import com.grocery.product.dto.ImageResponse;
import com.grocery.product.dto.ReorderImagesRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;

/** API quản lý ảnh sản phẩm (docs/api/products.md). Chỉ nối dây tới {@link ProductImageService}. */
@RestController
@RequestMapping("/api/admin/products/{productId}/images")
class ProductImageAdminController {

	private final ProductImageService service;

	ProductImageAdminController(ProductImageService service) {
		this.service = service;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ResponseEntity<ImageResponse> add(@PathVariable long productId, @RequestPart("file") MultipartFile file)
			throws IOException {
		ImageResponse created = service.add(productId, file.getBytes());
		return ResponseEntity.created(URI.create(created.url())).body(created);
	}

	@PutMapping("/order")
	ResponseEntity<Void> reorder(@PathVariable long productId, @Valid @RequestBody ReorderImagesRequest request) {
		service.reorder(productId, request);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{imageId}")
	ResponseEntity<Void> remove(@PathVariable long productId, @PathVariable long imageId) {
		service.remove(productId, imageId);
		return ResponseEntity.noContent().build();
	}

}
