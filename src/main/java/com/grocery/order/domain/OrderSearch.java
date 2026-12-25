package com.grocery.order.domain;

import com.grocery.common.text.LikePatterns;
import com.grocery.common.text.Phones;
import com.grocery.common.text.Texts;

import java.util.Locale;

/** Tìm đơn ở trang quản trị theo mã đơn, số điện thoại hoặc tên người nhận (không phân biệt hoa thường, dấu). */
public final class OrderSearch {

	private OrderSearch() {
	}

	/** Nội dung cột {@code orders.search_text}. Ngăn bằng xuống dòng để từ khoá không khớp vắt qua hai trường. */
	public static String text(OrderCode code, String phone, String recipientName) {
		return code.value().toLowerCase(Locale.ROOT) + "\n" + phone + "\n" + Texts.fold(recipientName);
	}

	/** Mẫu {@code LIKE} cho từ khoá. Số điện thoại gõ kiểu nào ({@code +84}, dấu cách, chấm) cũng tìm được. */
	public static String pattern(String keyword) {
		String phone = Phones.normalize(keyword);
		return LikePatterns.contains(phone != null && phone.matches(Phones.PATTERN) ? phone : keyword);
	}

}
