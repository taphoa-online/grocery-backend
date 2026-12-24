package com.grocery.product;

/**
 * Sản phẩm đang được tính năng khác dùng hay không — để chặn xoá. Tính năng đơn hàng cài đặt interface này nên package
 * sản phẩm không phụ thuộc vào package đơn hàng.
 */
public interface ProductUsage {

	/** Đã có trong ít nhất một đơn, kể cả đơn đã huỷ. */
	boolean isOrdered(long productId);

}
