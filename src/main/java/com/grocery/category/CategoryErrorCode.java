package com.grocery.category;

import com.grocery.common.error.ErrorCodeSpec;

/**
 * Mã lỗi nghiệp vụ của danh mục (contracts/categories-admin.md). Tên mã là hợp đồng với frontend: không
 * đổi tên, không xoá. Thông điệp tiếng Việt ở {@code messages.properties} khoá {@code error.<MÃ>}.
 */
public enum CategoryErrorCode implements ErrorCodeSpec {

	/** id/slug không tồn tại, hoặc (công khai) danh mục không hiển thị với khách. */
	CATEGORY_NOT_FOUND(404),

	/** {@code parentId} gửi lên không tồn tại. */
	CATEGORY_PARENT_NOT_FOUND(422),

	/** Cha là danh mục con (cấp 3), chọn chính nó, hoặc chuyển danh mục đang có con thành con. */
	CATEGORY_INVALID_PARENT(422),

	/** Tên trùng (không phân biệt hoa thường, khoảng trắng, dạng Unicode). */
	CATEGORY_NAME_DUPLICATED(409),

	/** {@code version} gửi lên khác bản hiện tại: người khác đã sửa. */
	CATEGORY_VERSION_CONFLICT(409),

	/** Danh sách sắp xếp thiếu, thừa, lặp, khác cấp, hoặc cha là danh mục con. */
	CATEGORY_ORDER_INVALID(422),

	/** Xoá danh mục còn danh mục con (sau này: còn sản phẩm). */
	CATEGORY_IN_USE(409),

	/** Vượt giới hạn tổng số danh mục hoặc số con mỗi danh mục gốc. Tham số {@code max}. */
	CATEGORY_LIMIT_REACHED(422);

	private final int httpStatus;

	CategoryErrorCode(int httpStatus) {
		this.httpStatus = httpStatus;
	}

	@Override
	public int httpStatus() {
		return httpStatus;
	}

}
