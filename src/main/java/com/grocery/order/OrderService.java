package com.grocery.order;

import com.grocery.cart.domain.CartToken;
import com.grocery.order.dto.CheckoutResponse;
import com.grocery.order.dto.OrderResponse;
import com.grocery.order.dto.PlaceOrderRequest;

import java.util.Optional;

/** Hợp đồng nghiệp vụ đơn hàng của khách. Cài đặt ở {@link OrderServiceImpl}. */
public interface OrderService {

	/** Tính tiền giỏ theo giá hiện tại. Chỉ đọc: không giữ hàng, không gia hạn giỏ. */
	CheckoutResponse checkout(Optional<CartToken> token);

	/**
	 * Đặt hàng: trừ tồn, ghi đơn và làm trống giỏ cùng một lúc, hoặc không làm gì. Thứ tự kiểm theo hợp đồng: khoá gửi
	 * lại → giỏ → bảng giá → cách trả tiền → số đơn đang chờ.
	 */
	PlaceResult place(Optional<CartToken> token, PlaceOrderRequest req);

	/** @param created {@code false} khi client gửi lại và nhận đơn đã tạo từ trước */
	record PlaceResult(OrderResponse order, boolean created) {
	}

}
