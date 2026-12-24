package com.grocery.cart;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface CartRepository extends JpaRepository<Cart, Long> {

	Optional<Cart> findByTokenHash(String tokenHash);

	/** Khoá giỏ tới hết transaction: mọi thao tác ghi của cùng một giỏ chạy lần lượt. Gọi trước khi đọc các món. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Cart c where c.tokenHash = :tokenHash")
	Optional<Cart> findForUpdate(@Param("tokenHash") String tokenHash);

	/** Một lượt giỏ quá hạn, id tăng dần, bắt đầu sau {@code afterId}. */
	@Query("select c.id from Cart c where c.expiresAt <= :now and c.id > :afterId order by c.id limit :size")
	List<Long> findExpiredIds(@Param("now") Instant now, @Param("afterId") long afterId, @Param("size") int size);

	/** Kiểm lại hạn ngay trong câu xoá: giỏ vừa được khách gia hạn thì giữ. Các món xoá theo nhờ CASCADE. */
	@Modifying
	@Query("delete from Cart c where c.id = :id and c.expiresAt <= :now")
	int deleteExpired(@Param("id") long id, @Param("now") Instant now);

}
