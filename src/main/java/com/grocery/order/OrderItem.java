package com.grocery.order;

import com.grocery.order.domain.OrderItemRow;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Bảng {@code order_item}: tên, SKU, đơn vị, giá chép lúc đặt, không đổi theo sản phẩm. */
@Entity
class OrderItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	private Long productId;

	private String productName;

	private String sku;

	private String unit;

	private long unitPrice;

	private int quantity;

	private long lineTotal;

	protected OrderItem() {
	}

	OrderItem(long orderId, long productId, String productName, String sku, String unit, long unitPrice, int quantity) {
		this.orderId = orderId;
		this.productId = productId;
		this.productName = productName;
		this.sku = sku;
		this.unit = unit;
		this.unitPrice = unitPrice;
		this.quantity = quantity;
		this.lineTotal = unitPrice * quantity;
	}

	OrderItemRow toRow() {
		return new OrderItemRow(productId, productName, sku, unit, unitPrice, quantity, lineTotal);
	}

}
