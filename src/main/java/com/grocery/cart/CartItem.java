package com.grocery.cart;

import com.grocery.cart.domain.CartItemRow;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;
import java.util.UUID;

/** Bảng {@code cart_item}: mỗi sản phẩm một dòng trong một giỏ. */
@Entity
class CartItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long cartId;

	private Long productId;

	private int quantity;

	/** Chỉ để báo giá đổi, không dùng tính tiền. */
	private long priceWhenAdded;

	private UUID lastAddKey;

	private Instant createdAt;

	private Instant updatedAt;

	protected CartItem() {
	}

	CartItem(long cartId, long productId, int quantity, long price, UUID addKey, Instant now) {
		this.cartId = cartId;
		this.productId = productId;
		this.quantity = quantity;
		this.priceWhenAdded = price;
		this.lastAddKey = addKey;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Khách thêm món đã có: {@code quantity} là số mới sau khi cộng dồn. */
	void add(int quantity, long price, UUID addKey, Instant now) {
		this.quantity = quantity;
		this.priceWhenAdded = price;
		this.lastAddKey = addKey;
		this.updatedAt = now;
	}

	/** Khách đặt số lượng mới ở trang giỏ, lúc đã thấy giá hiện tại. */
	void setQuantity(int quantity, long price, Instant now) {
		this.quantity = quantity;
		this.priceWhenAdded = price;
		this.updatedAt = now;
	}

	CartItemRow toRow() {
		return new CartItemRow(productId, quantity, priceWhenAdded, lastAddKey);
	}

}
