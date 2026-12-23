package com.grocery.product.domain;

import com.grocery.common.text.Texts;

import java.util.Locale;

/** Tìm sản phẩm ở trang quản trị: theo tên (không phân biệt hoa thường, dấu), SKU hoặc mã vạch. */
public final class ProductSearch {

	/** Mệnh đề đi kèm mọi {@code LIKE} dùng {@link #likePattern}. */
	public static final String ESCAPE_CLAUSE = " escape '\\'";

	private ProductSearch() {
	}

	/** Nội dung cột {@code search_text}. Ngăn bằng xuống dòng để từ khoá không khớp vắt qua hai trường. */
	public static String searchText(String name, String sku, String barcode) {
		String text = Texts.fold(name) + "\n" + sku.toLowerCase(Locale.ROOT);
		return barcode == null ? text : text + "\n" + barcode;
	}

	/** Mẫu {@code LIKE} cho từ khoá; {@code %}, {@code _}, {@code \\} là ký tự thường. Trống → {@code null} (không lọc). */
	public static String likePattern(String keyword) {
		String text = Texts.fold(Texts.normalizeToNull(keyword));
		if (text == null) {
			return null;
		}
		return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
	}

}
