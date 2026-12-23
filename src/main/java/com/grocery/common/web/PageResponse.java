package com.grocery.common.web;

import java.util.List;

/**
 * Một trang kết quả. {@code page} tính từ 1; trang vượt trang cuối có {@code items} rỗng.
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, long totalPages) {

	/** Số trang lớn nhất nhận từ client, để vị trí bắt đầu không tràn số nguyên. */
	public static final int MAX_PAGE = 100_000;

	public static final int MAX_SIZE = 100;

	public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalItems) {
		return new PageResponse<>(items, page, size, totalItems, totalPages(totalItems, size));
	}

	/** Số trang, làm tròn lên; không có dòng nào → 0. */
	static long totalPages(long totalItems, int size) {
		return (totalItems + size - 1) / size;
	}

}
