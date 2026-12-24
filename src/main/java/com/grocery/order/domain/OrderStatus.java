package com.grocery.order.domain;

/** Trạng thái đơn. Tên là hợp đồng với frontend; sơ đồ ở {@code docs/erd.md}. */
public enum OrderStatus {

	/** Vừa đặt: COD chờ cửa hàng xác nhận, chuyển khoản chờ tiền. */
	PENDING,

	CONFIRMED,

	SHIPPING,

	COMPLETED,

	/** Tồn kho đã được hoàn. Không có đường ra nên không thể hoàn hai lần. */
	CANCELLED

}
