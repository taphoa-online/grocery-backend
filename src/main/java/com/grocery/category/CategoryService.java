package com.grocery.category;

import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.CreateCategoryRequest;
import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;
import com.grocery.category.dto.ReorderCategoriesRequest;
import com.grocery.category.dto.UpdateCategoryRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

	/** Xoá hẳn; chặn khi còn danh mục con hoặc sản phẩm (FR-013, FR-015). */
	void delete(long id);

	// ---------------------------------------------------------------- cho tính năng khác (sản phẩm, giỏ hàng)

	/**
	 * Gọi trong transaction trước khi ghi bản ghi trỏ tới danh mục: giữ danh mục không bị xoá tới hết
	 * transaction. {@code false} nếu danh mục không tồn tại.
	 */
	boolean lockForReference(long id);

	/** Tên mọi danh mục theo id. */
	Map<Long, String> names();

	/** Id danh mục và các con của nó, gồm cả danh mục ẩn; id lạ → tập rỗng. */
	Set<Long> adminScope(long id);

	/** Id các danh mục khách thấy khi mở {@code slug}; rỗng nếu khách không thấy danh mục đó. */
	Optional<Set<Long>> publicScope(String slug);

	/** Id mọi danh mục khách thấy được. */
	Set<Long> visibleIds();

	/** Danh mục kèm danh mục cha nếu khách thấy được, ngược lại rỗng. */
	Optional<Found> publicCategory(long id);

}
