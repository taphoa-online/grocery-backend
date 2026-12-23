package com.grocery.product.image;

import com.grocery.product.image.domain.ImageRow;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

/** Bảng {@code product_image}: tên tệp trong kho ảnh và thứ tự hiển thị. */
@Entity
class ProductImage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long productId;

	private String fileName;

	private int sizeBytes;

	private int sortOrder;

	private Instant createdAt;

	protected ProductImage() {
	}

	ProductImage(long productId, String fileName, int sizeBytes, int sortOrder, Instant now) {
		this.productId = productId;
		this.fileName = fileName;
		this.sizeBytes = sizeBytes;
		this.sortOrder = sortOrder;
		this.createdAt = now;
	}

	ImageRow toRow() {
		return new ImageRow(id, productId, fileName, sortOrder);
	}

}
