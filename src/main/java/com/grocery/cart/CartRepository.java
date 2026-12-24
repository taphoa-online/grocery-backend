package com.grocery.cart;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface CartRepository extends JpaRepository<Cart, Long> {

	Optional<Cart> findByTokenHash(String tokenHash);

	/** Khoá giỏ tới hết transaction: mọi thao tác ghi của cùng một giỏ chạy lần lượt. Gọi trước khi đọc các món. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Cart c where c.tokenHash = :tokenHash")
	Optional<Cart> findForUpdate(@Param("tokenHash") String tokenHash);

}
