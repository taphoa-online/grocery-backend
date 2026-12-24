package com.grocery.cart.domain;

/** Tình trạng hiện tại của một món trong giỏ. Tên là hợp đồng với frontend. */
public enum ItemStatus {

	/** Mua được ngay với số lượng trong giỏ. */
	AVAILABLE,

	/** Còn hàng nhưng ít hơn số lượng trong giỏ. */
	INSUFFICIENT_STOCK,

	OUT_OF_STOCK,

	/** Sản phẩm hoặc danh mục của nó đang ẩn với khách. */
	UNAVAILABLE;

	/** Đang ẩn thì không nói gì thêm về tồn kho. */
	public static ItemStatus of(boolean visible, int stock, int quantity) {
		if (!visible) {
			return UNAVAILABLE;
		}
		if (stock <= 0) {
			return OUT_OF_STOCK;
		}
		return stock < quantity ? INSUFFICIENT_STOCK : AVAILABLE;
	}

}
