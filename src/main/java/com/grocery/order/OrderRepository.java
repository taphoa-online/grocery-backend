package com.grocery.order;

import com.grocery.order.domain.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface OrderRepository extends JpaRepository<Order, Long> {

	Optional<Order> findByIdempotencyKey(UUID idempotencyKey);

	Optional<Order> findByCode(String code);

	/** Khoá đơn tới hết transaction: mọi thao tác trên cùng một đơn chạy lần lượt. Gọi trước khi đọc thanh toán. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from CustomerOrder o where o.code = :code")
	Optional<Order> findForUpdate(@Param("code") String code);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from CustomerOrder o where o.id = :id")
	Optional<Order> findForUpdate(@Param("id") long id);

	/** Một lượt đơn chuyển khoản quá hạn, id tăng dần, bắt đầu sau {@code afterId}. COD không có hạn nên không lọt vào. */
	@Query("""
			select o.id from CustomerOrder o
			where o.status = com.grocery.order.domain.OrderStatus.PENDING and o.paymentDueAt <= :now and o.id > :afterId
			order by o.id limit :size
			""")
	List<Long> findOverdueIds(@Param("now") Instant now, @Param("afterId") long afterId, @Param("size") int size);

	long countByPhoneAndStatus(String phone, OrderStatus status);

}
