package com.grocery.order.dto;

import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentStatus;

import java.time.LocalDate;

/**
 * Điều kiện lọc danh sách đơn ở trang quản trị; trường {@code null} = không lọc.
 *
 * @param keyword tìm theo mã đơn, số điện thoại, tên người nhận
 * @param from    ngày đặt theo giờ Việt Nam, gồm cả ngày này
 * @param to      ngày đặt theo giờ Việt Nam, gồm cả ngày này
 */
public record OrderFilter(OrderStatus status, PaymentStatus paymentStatus, String keyword, LocalDate from,
		LocalDate to) {
}
