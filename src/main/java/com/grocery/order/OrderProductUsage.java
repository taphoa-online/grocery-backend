package com.grocery.order;

import com.grocery.product.ProductUsage;
import org.springframework.stereotype.Component;

/** Báo cho tính năng sản phẩm biết sản phẩm đã có trong đơn hay chưa. */
@Component
class OrderProductUsage implements ProductUsage {

	private final OrderItemRepository items;

	OrderProductUsage(OrderItemRepository items) {
		this.items = items;
	}

	@Override
	public boolean isOrdered(long productId) {
		return items.existsByProductId(productId);
	}

}
