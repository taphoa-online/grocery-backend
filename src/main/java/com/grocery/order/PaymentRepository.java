package com.grocery.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface PaymentRepository extends JpaRepository<Payment, Long> {

	/** Hiện mỗi đơn có đúng một dòng thanh toán. */
	Optional<Payment> findByOrderId(long orderId);

	List<Payment> findByOrderIdIn(Collection<Long> orderIds);

}
