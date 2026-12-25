package com.grocery.order;

import com.grocery.order.domain.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface OrderRepository extends JpaRepository<Order, Long> {

	Optional<Order> findByIdempotencyKey(UUID idempotencyKey);

	long countByPhoneAndStatus(String phone, OrderStatus status);

}
