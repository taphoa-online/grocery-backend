package com.grocery.cart;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface CartItemRepository extends JpaRepository<CartItem, Long> {

	/** Đúng thứ tự khách thêm vào. */
	List<CartItem> findByCartIdOrderById(long cartId);

	Optional<CartItem> findByCartIdAndProductId(long cartId, long productId);

	long countByCartId(long cartId);

}
