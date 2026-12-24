package com.grocery.order.domain;

/** Cách trả tiền. Tên là hợp đồng với frontend. */
public enum PaymentMethod {

	COD,

	/** Chuyển khoản thủ công, quản trị viên xác nhận. */
	BANK_TRANSFER

}
