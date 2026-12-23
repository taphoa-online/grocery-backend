package com.grocery.product;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface InventoryRepository extends JpaRepository<Inventory, Long> {

	/** Đọc và khoá dòng tồn kho tới hết transaction: người đến sau đọc được số và version mới nhất. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Inventory i where i.productId = :productId")
	Optional<Inventory> findForUpdate(@Param("productId") long productId);

}
