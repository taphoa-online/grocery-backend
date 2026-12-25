package com.grocery.order;

import com.grocery.order.domain.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

interface OrderRepository extends JpaRepository<Order, Long> {

	Optional<Order> findByIdempotencyKey(UUID idempotencyKey);

	Optional<Order> findByCode(String code);

	/** Khoá đơn tới hết transaction: mọi thao tác trên cùng một đơn chạy lần lượt. Gọi trước khi đọc thanh toán. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from CustomerOrder o where o.code = :code")
	Optional<Order> findForUpdate(@Param("code") String code);

	long countByPhoneAndStatus(String phone, OrderStatus status);

}
