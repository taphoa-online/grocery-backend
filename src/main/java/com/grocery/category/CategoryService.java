package com.grocery.category;

import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.CreateCategoryRequest;
import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;
import com.grocery.category.dto.ReorderCategoriesRequest;
import com.grocery.category.dto.UpdateCategoryRequest;

import java.util.List;

/**
 * Hợp đồng nghiệp vụ danh mục cho controller. Cài đặt ở {@link CategoryServiceImpl}.
 * <p>
 * Mọi thao tác ghi phải đi qua đây (không ghi thẳng bằng repository) vì mỗi thao tác ghi lấy khoá advisory
 * trước khi kiểm tra quy tắc.
 */
public interface CategoryService {

	// ---------------------------------------------------------------- đọc (quản trị)

	List<AdminCategoryResponse> tree();

	AdminCategoryResponse get(long id);

	// ---------------------------------------------------------------- đọc (công khai)

	/** Chỉ danh mục hiển thị với khách (FR-005b); không chứa trường nội bộ (FR-012). */
	List<PublicCategoryResponse> publicTree();

	/** Slug lạ và slug bị ẩn trả cùng một lỗi để không lộ danh mục ẩn. */
	PublicCategoryDetailResponse publicBySlug(String slug);

	// ---------------------------------------------------------------- ghi

	AdminCategoryResponse create(CreateCategoryRequest req);

	/** Thứ tự kiểm tra theo contract: tồn tại → version → cha → giới hạn → tên trùng. */
	AdminCategoryResponse update(long id, UpdateCategoryRequest req);

	/** Ghi lại {@code sort_order} của một cấp; không đổi {@code version}/{@code updatedAt}. */
	void reorder(ReorderCategoriesRequest req);

	/** Xoá hẳn; chặn khi còn danh mục con (FR-013, FR-015). */
	void delete(long id);

}
