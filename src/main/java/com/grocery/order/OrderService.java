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

	/** Sai mã, sai định dạng hay sai số điện thoại đều cùng một lỗi {@code ORDER_NOT_FOUND}. */
	OrderResponse lookup(String code, String phone);

	/** Khách tự huỷ khi đơn chưa được xác nhận, hoàn tồn. Huỷ lại đơn đã huỷ thì thôi, không phải lỗi. */
	OrderResponse cancel(String code, String phone);

	/**
	 * Huỷ đơn chuyển khoản quá hạn, hoàn tồn. Khoá đơn rồi mới kiểm lại: đơn vừa được xác nhận tiền thì giữ.
	 *
	 * @return {@code false} khi không còn gì phải huỷ
	 */
	boolean cancelIfOverdue(long orderId);

	/** @param created {@code false} khi client gửi lại và nhận đơn đã tạo từ trước */
	record PlaceResult(OrderResponse order, boolean created) {
	}

}
