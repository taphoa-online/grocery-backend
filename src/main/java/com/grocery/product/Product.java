package com.grocery.product;

import com.grocery.product.domain.ProductRow;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.time.Instant;

/** Bảng {@code product}. Chỉ giữ dữ liệu; quyết định nằm trong {@code com.grocery.product.domain}. */
@Entity
public class Product {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Giữ dạng id (không quan hệ lazy) để không phát sinh truy vấn ngầm. */
	private Long categoryId;

	private String name;

	private String nameKey;

	private String slug;

	private String description;

	private String unit;

	private String brand;

	private String sku;

	private String barcode;

	private long price;

	private boolean visible;

	private String searchText;

	@Version
	private long version;

	private Instant createdAt;

	private Instant updatedAt;

	protected Product() {
	}

	/** Sản phẩm mới. {@code nameKey} và {@code searchText} do hàm pure tính từ {@code details}. */
	public Product(Details details, String nameKey, String slug, String searchText, Instant now) {
		this.slug = slug;
		this.createdAt = now;
		update(details, nameKey, searchText, now);
	}

	/** Ghi mọi trường sửa được. Slug không bao giờ đổi (FR-005). */
	public final void update(Details details, String nameKey, String searchText, Instant now) {
		this.categoryId = details.categoryId();
		this.name = details.name();
		this.nameKey = nameKey;
		this.description = details.description();
		this.unit = details.unit();
		this.brand = details.brand();
		this.sku = details.sku();
		this.barcode = details.barcode();
		this.price = details.price();
		this.visible = details.visible();
		this.searchText = searchText;
		this.updatedAt = now;
	}

	/** Các trường quản trị viên nhập. */
	public record Details(long categoryId, String name, String description, String unit, String brand, String sku,
			String barcode, long price, boolean visible) {
	}

	public ProductRow toRow() {
		return new ProductRow(id, categoryId, name, slug, description, unit, brand, sku, barcode, price, visible,
				version, createdAt, updatedAt);
	}

	public Long getId() {
		return id;
	}

}
