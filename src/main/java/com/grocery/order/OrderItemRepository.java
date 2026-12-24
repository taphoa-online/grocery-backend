package com.grocery.order;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

	boolean existsByProductId(long productId);

}
