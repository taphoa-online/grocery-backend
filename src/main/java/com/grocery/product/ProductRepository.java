package com.grocery.product;

import com.grocery.product.domain.ProductSearch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ProductRepository extends JpaRepository<Product, Long> {

	/** Khoá ghi sản phẩm trong transaction hiện tại; tạo / sửa / xoá sản phẩm phải gọi hàm này đầu tiên. */
	@Query(value = "select 1 from (select pg_advisory_xact_lock(:key)) as l", nativeQuery = true)
	Integer lockForWrite(@Param("key") long key);

	boolean existsByNameKey(String nameKey);

	boolean existsBySku(String sku);

	boolean existsByBarcode(String barcode);

	boolean existsByNameKeyAndIdNot(String nameKey, Long id);

	boolean existsBySkuAndIdNot(String sku, Long id);

	boolean existsByBarcodeAndIdNot(String barcode, Long id);

	/** Mọi slug bằng {@code base} hoặc dạng {@code base-…} — đầu vào cho {@code Slugs.allocate}. */
	@Query("select p.slug from Product p where p.slug = :base or p.slug like concat(:base, '-%')")
	List<String> findSlugsWithPrefix(@Param("base") String base);

	long countByCategoryId(long categoryId);

	Optional<Product> findBySlug(String slug);

	/** Giữ sản phẩm không bị xoá tới hết transaction; {@code null} nếu không có. Gọi trước khi đọc sản phẩm. */
	@Query(value = "select id from product where slug = :slug for key share", nativeQuery = true)
	Long lockForReference(@Param("slug") String slug);

	/** Như {@link #lockForReference} cho nhiều sản phẩm, theo id tăng dần để hai đơn không khoá chéo nhau. */
	@Query(value = "select id from product where id in (:ids) order by id for key share", nativeQuery = true)
	List<Long> lockAllForReference(@Param("ids") Collection<Long> ids);

	@Query(value = "select nextval('product_sku_seq')", nativeQuery = true)
	long nextSkuNumber();

	/**
	 * Một trang sản phẩm.
	 *
	 * @param anyCategory {@code true} = bỏ qua {@code categoryIds}
	 * @param visible     {@code null} = cả hiện lẫn ẩn
	 * @param pattern     từ {@link ProductSearch#likePattern}; {@code null} = không lọc
	 */
	@Query("select p from Product p where (:anyCategory = true or p.categoryId in :categoryIds) "
			+ "and (:visible is null or p.visible = :visible) "
			+ "and (:pattern is null or p.searchText like :pattern" + ProductSearch.ESCAPE_CLAUSE + ")")
	Page<Product> search(@Param("anyCategory") boolean anyCategory,
			@Param("categoryIds") Collection<Long> categoryIds, @Param("visible") Boolean visible,
			@Param("pattern") String pattern, Pageable pageable);

}
