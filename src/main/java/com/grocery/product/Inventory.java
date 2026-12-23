package com.grocery.product;

import com.grocery.product.domain.StockRow;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.time.Instant;

/** Bảng {@code inventory}: tồn kho, quan hệ 1–1 với {@link Product}, có {@code version} riêng. */
@Entity
public class Inventory {

	@Id
	private Long productId;

	private int quantity;

	/** Kiểu {@code Long}: id gán tay nên JPA dựa vào {@code version == null} để biết đây là dòng mới. */
	@Version
	private Long version;

	private Instant updatedAt;

	protected Inventory() {
	}

	public Inventory(Long productId, int quantity, Instant now) {
		this.productId = productId;
		this.quantity = quantity;
		this.updatedAt = now;
	}

	public void setQuantity(int quantity, Instant now) {
		this.quantity = quantity;
		this.updatedAt = now;
	}

	public StockRow toRow() {
		return new StockRow(quantity, version, updatedAt);
	}

	public Long getProductId() {
		return productId;
	}

}
