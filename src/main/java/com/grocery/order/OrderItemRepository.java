package com.grocery.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

	boolean existsByProductId(long productId);

	List<OrderItem> findByOrderIdOrderById(long orderId);

}
