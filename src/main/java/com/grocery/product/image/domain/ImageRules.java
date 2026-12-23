package com.grocery.product.image.domain;

import com.grocery.common.error.RuleViolation;
import com.grocery.product.ProductErrorCode;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Quy tắc ảnh của một sản phẩm. */
public final class ImageRules {

	public static final int MAX_IMAGES = 8;

	/** Tệp mới hơn mức này có thể thuộc một lượt tải lên chưa ghi xong bảng. */
	static final Duration ORPHAN_MIN_AGE = Duration.ofHours(24);

	/** Phanh an toàn: vượt CẢ hai ngưỡng thì không xoá gì. */
	static final int BRAKE_MIN_FILES = 100;

	static final int BRAKE_PERCENT = 20;

	private ImageRules() {
	}

	/** @param currentCount số ảnh hiện có, chưa tính ảnh sắp thêm */
	public static Optional<RuleViolation> checkLimit(long currentCount) {
		return currentCount < MAX_IMAGES ? Optional.empty()
				: Optional.of(new RuleViolation(ProductErrorCode.PRODUCT_IMAGE_LIMIT_REACHED, Map.of("max", MAX_IMAGES)));
	}

	/** Ảnh mới đứng cuối. {@code currentMax} là {@code null} khi chưa có ảnh nào. */
	public static int nextSortOrder(Integer currentMax) {
		return currentMax == null ? 0 : currentMax + 1;
	}

	/**
	 * Tệp thừa cần dọn: có trong kho, không có trong bảng, cũ hơn {@link #ORPHAN_MIN_AGE}. Tệp có tên lạ (không do
	 * ứng dụng đặt) được giữ nguyên.
	 * <p>
	 * Quá nhiều tệp thừa một lúc nhiều khả năng là nối nhầm database hoặc database vừa khôi phục từ bản cũ, nên khi
	 * đó không xoá gì ({@code blocked}).
	 */
	public static OrphanPlan selectOrphans(Collection<StoredFile> stored, Set<String> known, Instant now) {
		Instant cutoff = now.minus(ORPHAN_MIN_AGE);
		List<String> orphans = stored.stream()
			.filter(f -> f.lastModified().isBefore(cutoff))
			.map(StoredFile::fileName)
			.filter(name -> !known.contains(name) && ImageFiles.typeOf(name).isPresent())
			.toList();
		boolean blocked = orphans.size() > BRAKE_MIN_FILES
				&& orphans.size() * 100L > stored.size() * (long) BRAKE_PERCENT;
		return new OrphanPlan(blocked ? List.of() : orphans, orphans.size(), blocked);
	}

	/**
	 * @param toDelete rỗng khi {@code blocked}
	 * @param found    số tệp thừa tìm thấy, kể cả khi {@code blocked}
	 */
	public record OrphanPlan(List<String> toDelete, int found, boolean blocked) {
	}

}
