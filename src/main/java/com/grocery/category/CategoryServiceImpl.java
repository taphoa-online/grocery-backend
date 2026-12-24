package com.grocery.category;

import com.grocery.category.domain.CategoryMapper;
import com.grocery.category.domain.CategoryNode;
import com.grocery.category.domain.CategoryRules.LimitCheck;
import com.grocery.category.domain.CategoryRules.ParentCheck;
import com.grocery.category.domain.CategoryRules.ParentInfo;
import com.grocery.category.domain.CategoryRules.Placement;
import com.grocery.category.domain.CategoryRow;
import com.grocery.category.domain.CategoryRules;
import com.grocery.category.domain.CategoryTree.Mode;
import com.grocery.category.domain.CategoryScopes;
import com.grocery.category.domain.CategoryTree;
import com.grocery.category.domain.CategoryTree.Found;
import com.grocery.category.dto.AdminCategoryResponse;
import com.grocery.category.dto.CreateCategoryRequest;
import com.grocery.category.dto.PublicCategoryDetailResponse;
import com.grocery.category.dto.PublicCategoryResponse;
import com.grocery.category.dto.ReorderCategoriesRequest;
import com.grocery.category.dto.UpdateCategoryRequest;
import com.grocery.common.error.BusinessException;
import com.grocery.common.error.RuleViolation;
import com.grocery.common.order.OrderPlanner;
import com.grocery.common.text.Slugs;
import com.grocery.common.text.Texts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nối dây cho danh mục: khoá → đọc → gọi hàm pure → ghi. Không có quyết định nghiệp vụ nào ở đây ngoài
 * "hàm pure báo vi phạm thì ném" (constitution I).
 * <p>
 * Mọi thao tác ghi gọi {@link CategoryRepository#lockForWrite} đầu tiên để các quy tắc kiểm-rồi-ghi (trùng
 * tên, giới hạn, cha–con, slug) đúng khi nhiều người thao tác cùng lúc (research.md R1).
 */
@Service
@Transactional
public class CategoryServiceImpl implements CategoryService {

	/** Khoá advisory dành riêng cho ghi danh mục. */
	static final long CATEGORY_WRITE_LOCK = 2_002_001L;

	/** Slug dùng khi tên không còn ký tự chữ/số nào (vd. chỉ có emoji). */
	private static final String SLUG_FALLBACK = "danh-muc";

	private static final Logger log = LoggerFactory.getLogger(CategoryServiceImpl.class);

	private final CategoryRepository repository;

	private final CategoryUsage usage;

	private final Clock clock;

	CategoryServiceImpl(CategoryRepository repository, CategoryUsage usage, Clock clock) {
		this.repository = repository;
		this.usage = usage;
		this.clock = clock;
	}

	// ---------------------------------------------------------------- đọc (quản trị)

	@Transactional(readOnly = true)
	@Override
	public List<AdminCategoryResponse> tree() {
		return adminTree().stream().map(CategoryMapper::toAdmin).toList();
	}

	@Transactional(readOnly = true)
	@Override
	public AdminCategoryResponse get(long id) {
		return CategoryTree.findById(adminTree(), id)
			.map(found -> CategoryMapper.toAdmin(found.node()))
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
	}

	// ---------------------------------------------------------------- đọc (công khai)

	/** Chỉ danh mục hiển thị với khách (FR-005b); không chứa trường nội bộ (FR-012). */
	@Transactional(readOnly = true)
	@Override
	public List<PublicCategoryResponse> publicTree() {
		return publicNodes().stream().map(CategoryMapper::toPublic).toList();
	}

	/** Slug lạ và slug bị ẩn trả cùng một lỗi để không lộ danh mục ẩn. */
	@Transactional(readOnly = true)
	@Override
	public PublicCategoryDetailResponse publicBySlug(String slug) {
		return CategoryTree.findBySlug(publicNodes(), slug)
			.map(CategoryMapper::toPublicDetail)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
	}

	// ---------------------------------------------------------------- ghi

	@Override
	public AdminCategoryResponse create(CreateCategoryRequest req) {
		repository.lockForWrite(CATEGORY_WRITE_LOCK);

		Long parentId = req.parentId();
		throwIf(CategoryRules.checkParent(new ParentCheck(null, false, parentId, parentInfo(parentId))));
		throwIf(CategoryRules.checkLimits(
				new LimitCheck(true, repository.count(), null, parentId, repository.countInLevel(parentId))));
		String nameKey = Texts.key(req.name());
		failIf(repository.existsByNameKey(nameKey), CategoryErrorCode.CATEGORY_NAME_DUPLICATED);

		String base = Slugs.slugify(req.name(), SLUG_FALLBACK);
		String slug = Slugs.allocate(base, new HashSet<>(repository.findSlugsWithPrefix(base)));
		int sortOrder = CategoryRules.nextSortOrder(repository.maxSortOrder(parentId));

		Category saved = repository.saveAndFlush(new Category(parentId, req.name(), nameKey, req.description(), slug,
				sortOrder, Instant.now(clock)));
		log.info("category.created id={} slug={} parentId={}", saved.getId(), saved.getSlug(), parentId);
		return CategoryMapper.toAdmin(new CategoryNode(saved.toRow(), List.of()));
	}

	/** Thứ tự kiểm tra theo contract: tồn tại → version → cha → giới hạn → tên trùng. */
	@Override
	public AdminCategoryResponse update(long id, UpdateCategoryRequest req) {
		repository.lockForWrite(CATEGORY_WRITE_LOCK);

		Category current = repository.findById(id)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
		throwIf(CategoryRules.checkVersion(req.version(), current.getVersion()));

		Long parentId = req.parentId();
		boolean hasChildren = repository.countInLevel(id) > 0;
		throwIf(CategoryRules.checkParent(new ParentCheck(id, hasChildren, parentId, parentInfo(parentId))));
		throwIf(CategoryRules.checkLimits(new LimitCheck(false, repository.count(), current.getParentId(), parentId,
				repository.countInLevel(parentId))));
		String nameKey = Texts.key(req.name());
		failIf(repository.existsByNameKeyAndIdNot(nameKey, id), CategoryErrorCode.CATEGORY_NAME_DUPLICATED);

		Placement placement = CategoryRules.placement(current.getParentId(), current.getSortOrder(), parentId,
				repository.maxSortOrder(parentId));
		current.update(req.name(), nameKey, req.description(), req.visible(), placement.parentId(),
				placement.sortOrder(), Instant.now(clock));
		repository.saveAndFlush(current);
		log.info("category.updated id={} parentId={} version={}", id, placement.parentId(), current.getVersion());
		return get(id);
	}

	/** Ghi lại {@code sort_order} của một cấp; không đổi {@code version}/{@code updatedAt} (research.md R2). */
	@Override
	public void reorder(ReorderCategoriesRequest req) {
		repository.lockForWrite(CATEGORY_WRITE_LOCK);

		Long parentId = req.parentId();
		throwIf(CategoryRules.checkReorderParent(parentId, parentInfo(parentId)));
		Map<Long, Integer> positions = OrderPlanner.plan(repository.findIdsInLevel(parentId), req.orderedIds())
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_ORDER_INVALID));

		positions.forEach(repository::updateSortOrder);
		log.info("category.reordered parentId={} count={}", parentId, positions.size());
	}

	/** Xoá hẳn; chặn khi còn danh mục con hoặc sản phẩm. Phải khoá dòng trước rồi mới đếm sản phẩm. */
	@Override
	public void delete(long id) {
		repository.lockForWrite(CATEGORY_WRITE_LOCK);

		Category current = repository.findById(id)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
		repository.lockForDelete(id);
		throwIf(CategoryRules.checkDeletable(repository.countInLevel(id), usage.countProducts(id)));

		repository.delete(current);
		repository.flush();
		log.info("category.deleted id={} slug={}", id, current.getSlug());
	}

	// ---------------------------------------------------------------- cho tính năng khác (sản phẩm)

	/** Bắt buộc có transaction của bên gọi: khoá phải sống tới khi bên gọi ghi xong. */
	@Transactional(propagation = Propagation.MANDATORY)
	@Override
	public boolean lockForReference(long id) {
		return repository.lockForReference(id) != null;
	}

	@Transactional(readOnly = true)
	@Override
	public Map<Long, String> names() {
		return repository.findAllRows().stream().collect(Collectors.toMap(CategoryRow::id, CategoryRow::name));
	}

	@Transactional(readOnly = true)
	@Override
	public Set<Long> adminScope(long id) {
		return CategoryScopes.adminIds(repository.findAllRows(), id);
	}

	@Transactional(readOnly = true)
	@Override
	public Optional<Set<Long>> publicScope(String slug) {
		return CategoryScopes.publicIds(repository.findAllRows(), slug);
	}

	@Transactional(readOnly = true)
	@Override
	public Set<Long> visibleIds() {
		return CategoryScopes.visibleIds(repository.findAllRows());
	}

	@Transactional(readOnly = true)
	@Override
	public Optional<Found> publicCategory(long id) {
		return CategoryScopes.publicCategory(repository.findAllRows(), id);
	}

	// ---------------------------------------------------------------- tiện ích nối dây

	private List<CategoryNode> adminTree() {
		return CategoryTree.build(repository.findAllRows(), Mode.ADMIN);
	}

	private List<CategoryNode> publicNodes() {
		return CategoryTree.build(repository.findAllRows(), Mode.PUBLIC);
	}

	/** Thông tin cha theo id; {@code null} khi không gửi id hoặc không tìm thấy (hàm pure tự phân biệt). */
	private ParentInfo parentInfo(Long parentId) {
		return Optional.ofNullable(parentId)
			.flatMap(repository::findById)
			.map(p -> new ParentInfo(p.getId(), p.getParentId()))
			.orElse(null);
	}

	private static void throwIf(Optional<RuleViolation> violation) {
		violation.ifPresent(v -> {
			throw new BusinessException(v.code(), v.params());
		});
	}

	private static void failIf(boolean condition, CategoryErrorCode code) {
		if (condition) {
			throw new BusinessException(code);
		}
	}

}
