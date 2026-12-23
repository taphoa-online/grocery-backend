package com.grocery.category;

import com.grocery.category.domain.CategoryRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface CategoryRepository extends JpaRepository<Category, Long> {

	/**
	 * Khoá ghi danh mục trong transaction hiện tại (research.md R1); tự nhả khi commit/rollback. Mọi thao tác
	 * ghi danh mục phải gọi hàm này đầu tiên.
	 */
	@Query(value = "select 1 from (select pg_advisory_xact_lock(:key)) as l", nativeQuery = true)
	Integer lockForWrite(@Param("key") long key);

	/**
	 * Giữ dòng danh mục không bị xoá tới hết transaction (không cản sửa tên, sắp xếp); {@code null} nếu không
	 * tồn tại. Viết native vì khoá JPA không có mức {@code KEY SHARE}.
	 */
	@Query(value = "select id from category where id = :id for key share", nativeQuery = true)
	Long lockForReference(@Param("id") long id);

	/**
	 * Khoá dòng danh mục trước khi xoá: chờ mọi {@link #lockForReference} đang giữ và chặn các lượt mới. Viết
	 * native vì {@code PESSIMISTIC_WRITE} của Hibernate trên PostgreSQL là {@code FOR NO KEY UPDATE}, không chặn
	 * {@code FOR KEY SHARE}.
	 */
	@Query(value = "select id from category where id = :id for update", nativeQuery = true)
	Long lockForDelete(@Param("id") long id);

	boolean existsByNameKey(String nameKey);

	boolean existsByNameKeyAndIdNot(String nameKey, Long id);

	/** Mọi slug bằng {@code base} hoặc dạng {@code base-…} — đầu vào cho {@code Slugs.allocate}. */
	@Query("select c.slug from Category c where c.slug = :base or c.slug like concat(:base, '-%')")
	List<String> findSlugsWithPrefix(@Param("base") String base);

	/** Số con của một danh mục; {@code parentId = null} đếm danh mục gốc. */
	@Query("select count(c) from Category c where (:parentId is null and c.parentId is null) or c.parentId = :parentId")
	long countInLevel(@Param("parentId") Long parentId);

	/** Thứ tự lớn nhất trong một cấp; {@code null} nếu cấp rỗng. */
	@Query("select max(c.sortOrder) from Category c "
			+ "where (:parentId is null and c.parentId is null) or c.parentId = :parentId")
	Integer maxSortOrder(@Param("parentId") Long parentId);

	@Query("select c.id from Category c where (:parentId is null and c.parentId is null) or c.parentId = :parentId")
	List<Long> findIdsInLevel(@Param("parentId") Long parentId);

	/** Toàn bộ danh mục ở dạng dữ liệu thuần (≤ 500 dòng — research.md R6). */
	@Query("select new com.grocery.category.domain.CategoryRow(c.id, c.parentId, c.name, c.slug, c.description, "
			+ "c.visible, c.sortOrder, c.version, c.createdAt, c.updatedAt) from Category c")
	List<CategoryRow> findAllRows();

	/** Đổi thứ tự mà không tăng {@code version} và không đổi {@code updatedAt} (research.md R2). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Category c set c.sortOrder = :sortOrder where c.id = :id")
	int updateSortOrder(@Param("id") Long id, @Param("sortOrder") int sortOrder);

}
