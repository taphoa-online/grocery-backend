package com.grocery.product;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface InventoryRepository extends JpaRepository<Inventory, Long> {

	/** Đọc và khoá dòng tồn kho tới hết transaction: người đến sau đọc được số và version mới nhất. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Inventory i where i.productId = :productId")
	Optional<Inventory> findForUpdate(@Param("productId") long productId);

	/**
	 * Khoá nhiều dòng tồn kho theo id tăng dần: hai đơn có chung nhiều món mà khoá khác thứ tự sẽ khoá chéo nhau. Gọi
	 * trước khi đọc số tồn.
	 */
	@Query(value = "select product_id from inventory where product_id in (:ids) order by product_id for update",
			nativeQuery = true)
	List<Long> lockAll(@Param("ids") Collection<Long> ids);

}
