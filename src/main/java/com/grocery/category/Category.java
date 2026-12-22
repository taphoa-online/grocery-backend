package com.grocery.category;

import com.grocery.category.domain.CategoryRow;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * Bảng {@code category} (data-model.md §1). Không chứa quy tắc nghiệp vụ — chỉ giữ dữ liệu; quyết định nằm
 * trong {@code com.grocery.category.domain}.
 */
@Entity
public class Category {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** {@code null} = danh mục gốc. Giữ dạng id (không quan hệ lazy) — dựng cây bằng hàm pure. */
	private Long parentId;

	private String name;

	private String nameKey;

	private String description;

	private String slug;

	private boolean visible;

	private int sortOrder;

	@Version
	private long version;

	private Instant createdAt;

	private Instant updatedAt;

	protected Category() {
	}

	public Category(Long parentId, String name, String nameKey, String description, String slug, int sortOrder,
			Instant now) {
		this.parentId = parentId;
		this.name = name;
		this.nameKey = nameKey;
		this.description = description;
		this.slug = slug;
		this.visible = true;
		this.sortOrder = sortOrder;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Ghi các trường sửa được (FR-008, FR-009, FR-005a). Slug không bao giờ đổi. */
	public void update(String name, String nameKey, String description, boolean visible, Long parentId,
			int sortOrder, Instant now) {
		this.name = name;
		this.nameKey = nameKey;
		this.description = description;
		this.visible = visible;
		this.parentId = parentId;
		this.sortOrder = sortOrder;
		this.updatedAt = now;
	}

	public CategoryRow toRow() {
		return new CategoryRow(id, parentId, name, slug, description, visible, sortOrder, version, createdAt,
				updatedAt);
	}

	public Long getId() {
		return id;
	}

	public Long getParentId() {
		return parentId;
	}

	public String getSlug() {
		return slug;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public long getVersion() {
		return version;
	}

}
