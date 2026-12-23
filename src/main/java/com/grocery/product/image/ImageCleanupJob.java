package com.grocery.product.image;

import com.grocery.common.error.BusinessException;
import com.grocery.product.image.domain.ImageRules;
import com.grocery.product.image.domain.ImageRules.OrphanPlan;
import com.grocery.product.image.domain.StoredFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;

/**
 * Dọn tệp ảnh không còn dòng nào trỏ tới (research R5): tải lên hỏng giữa chừng, hoặc kho lỗi đúng lúc gỡ ảnh. Chạy
 * trùng hay chạy lại đều vô hại.
 */
@Component
class ImageCleanupJob {

	private static final Logger log = LoggerFactory.getLogger(ImageCleanupJob.class);

	private final ImageStore store;

	private final ProductImageRepository images;

	private final Clock clock;

	ImageCleanupJob(ImageStore store, ProductImageRepository images, Clock clock) {
		this.store = store;
		this.images = images;
		this.clock = clock;
	}

	/** Lần đầu sau 10 phút, sau đó cách nhau 24 giờ, không chồng lần. */
	@Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT24H")
	void cleanup() {
		try {
			List<StoredFile> stored = store.list();
			OrphanPlan plan = ImageRules.selectOrphans(stored, images.findAllFileNames(), clock.instant());
			if (plan.blocked()) {
				log.error("image.cleanup.blocked stored={} orphans={} — quá nhiều tệp thừa, không xoá gì; kiểm tra xem "
						+ "ứng dụng có đang nối đúng database không", stored.size(), plan.found());
				return;
			}
			plan.toDelete().forEach(store::delete);
			log.info("image.cleanup stored={} deleted={}", stored.size(), plan.toDelete().size());
		}
		catch (BusinessException ex) {
			log.warn("image.cleanup.skipped — kho ảnh không truy cập được, thử lại lần sau");
		}
	}

}
