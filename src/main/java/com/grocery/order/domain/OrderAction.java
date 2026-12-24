package com.grocery.order.domain;

/** Thao tác trên đơn đã đặt. Được phép hay không do {@link OrderFlow} quyết định. */
public enum OrderAction {

	/** Chỉ cho COD; đơn chuyển khoản tự xác nhận khi {@link #RECEIVE_PAYMENT}. */
	CONFIRM,

	SHIP,

	COMPLETE,

	CANCEL,

	/** Quản trị viên thấy tiền chuyển khoản đã vào tài khoản. */
	RECEIVE_PAYMENT,

	/** Quản trị viên đã chuyển trả tiền của đơn đã huỷ. */
	REFUND

}
