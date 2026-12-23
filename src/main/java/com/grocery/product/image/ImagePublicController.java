package com.grocery.product.image;

import com.grocery.product.image.ProductImageService.ImageContent;
import com.grocery.product.image.domain.ImageFiles;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Cho khách xem ảnh. Tên tệp ngẫu nhiên và không bao giờ bị ghi đè nên trình duyệt giữ được vĩnh viễn. */
@RestController
class ImagePublicController {

	private static final CacheControl FOREVER = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

	private final ProductImageService service;

	ImagePublicController(ProductImageService service) {
		this.service = service;
	}

	@GetMapping(ImageFiles.URL_PREFIX + "{fileName}")
	ResponseEntity<byte[]> open(@PathVariable String fileName) {
		ImageContent image = service.open(fileName);
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(image.type().contentType()))
			.cacheControl(FOREVER)
			.body(image.bytes());
	}

}
