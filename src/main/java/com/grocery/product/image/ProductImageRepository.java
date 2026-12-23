package com.grocery.product.image;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

	@Query(value = "select exists(select 1 from product where id = :id)", nativeQuery = true)
	boolean productExists(@Param("id") long id);

	/**
	 * Khoá dòng sản phẩm tới hết transaction để các thao tác ảnh của cùng sản phẩm chạy lần lượt; {@code null} nếu
	 * sản phẩm không tồn tại. Gọi trước khi đếm hay đọc ảnh.
	 */
	@Query(value = "select id from product where id = :id for update", nativeQuery = true)
	Long lockProduct(@Param("id") long id);

	long countByProductId(long productId);

	/** {@code null} khi chưa có ảnh nào. */
	@Query("select max(i.sortOrder) from ProductImage i where i.productId = :productId")
	Integer maxSortOrder(@Param("productId") long productId);

	/** Ảnh của nhiều sản phẩm trong một truy vấn, đúng thứ tự hiển thị trong từng sản phẩm. */
	@Query("select i from ProductImage i where i.productId in :productIds order by i.sortOrder, i.id")
	List<ProductImage> findOrdered(@Param("productIds") Collection<Long> productIds);

	Optional<ProductImage> findByIdAndProductId(long id, long productId);

	@Query("select i.fileName from ProductImage i")
	Set<String> findAllFileNames();

	@Modifying
	@Query("update ProductImage i set i.sortOrder = :sortOrder where i.id = :id")
	void updateSortOrder(@Param("id") long id, @Param("sortOrder") int sortOrder);

}
