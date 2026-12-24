package com.grocery.cart;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Dọn giỏ quá hạn mỗi giờ. Giỏ quá hạn đã bị coi là không có nên job chạy trễ, chạy trùng hay dừng giữa chừng đều vô hại.
 * <p>
 * Mỗi giỏ một transaction, không gộp: xoá nhiều giỏ trong một transaction sẽ khoá chéo với việc xoá sản phẩm ở CMS.
 */
@Component
class CartCleanupJob {

	static final int BATCH_SIZE = 1_000;

	/** Lỗi nhiều lần nghĩa là database có vấn đề chung, thử tiếp từng giỏ chỉ tốn thời gian. */
	static final int MAX_FAILURES = 10;

	private static final Logger log = LoggerFactory.getLogger(CartCleanupJob.class);

	private final CartRepository carts;

	private final Clock clock;

	private final TransactionTemplate tx;

	CartCleanupJob(CartRepository carts, Clock clock, PlatformTransactionManager transactionManager) {
		this.carts = carts;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
	}

	/** Lần đầu sau 5 phút, sau đó cách nhau 1 giờ tính từ lúc xong, không chồng lần. */
	@Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT1H")
	void cleanup() {
		Instant now = clock.instant();
		int deleted = 0;
		int failed = 0;
		long lastId = 0;
		List<Long> ids;
		do {
			ids = carts.findExpiredIds(now, lastId, BATCH_SIZE);
			for (long id : ids) {
				lastId = id;
				try {
					deleted += tx.execute(s -> carts.deleteExpired(id, now));
				}
				catch (DataAccessException | TransactionException ex) {
					log.warn("cart.cleanup.failed cartId={} — bỏ qua, lần sau thử lại", id, ex);
					if (++failed >= MAX_FAILURES) {
						log.error("cart.cleanup.stopped deleted={} failed={} — quá nhiều lỗi", deleted, failed);
						return;
					}
				}
			}
		}
		while (ids.size() == BATCH_SIZE);
		log.info("cart.cleanup deleted={} failed={}", deleted, failed);
	}

}
