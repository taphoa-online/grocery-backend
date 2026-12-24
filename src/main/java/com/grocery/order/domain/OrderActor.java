package com.grocery.order.domain;

/** Ai làm thay đổi đơn. */
public enum OrderActor {

	CUSTOMER, ADMIN,

	/** Job tự huỷ đơn quá hạn. */
	SYSTEM

}
