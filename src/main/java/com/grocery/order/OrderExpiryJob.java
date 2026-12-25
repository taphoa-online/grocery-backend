package com.grocery.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Tự huỷ đơn chuyển khoản quá hạn để trả hàng về kho. Mỗi đơn một transaction và kiểm lại sau khi khoá, nên chạy trễ,
 * chạy trùng trên nhiều máy hay dừng giữa chừng đều vô hại.
 */
@Component
class OrderExpiryJob {

	static final int BATCH_SIZE = 100;

	/** Lỗi nhiều lần nghĩa là database có vấn đề chung, thử tiếp từng đơn chỉ tốn thời gian. */
	static final int MAX_FAILURES = 10;

	private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

	private final OrderRepository orders;

	private final OrderService service;

	private final Clock clock;

	OrderExpiryJob(OrderRepository orders, OrderService service, Clock clock) {
		this.orders = orders;
		this.service = service;
		this.clock = clock;
	}

	/** Lần đầu sau 1 phút, sau đó cách nhau 5 phút tính từ lúc xong, không chồng lần. */
	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
	void cancelOverdue() {
		Instant now = clock.instant();
		int cancelled = 0;
		int failed = 0;
		long lastId = 0;
		List<Long> ids;
		do {
			ids = orders.findOverdueIds(now, lastId, BATCH_SIZE);
			for (long id : ids) {
				lastId = id;
				try {
					cancelled += service.cancelIfOverdue(id) ? 1 : 0;
				}
				// Bắt mọi lỗi: một đơn hỏng dữ liệu không được giữ hàng của các đơn sau.
				catch (RuntimeException ex) {
					log.warn("order.expiry.failed orderId={} — bỏ qua, lần sau thử lại", id, ex);
					if (++failed >= MAX_FAILURES) {
						log.error("order.expiry.stopped cancelled={} failed={} — quá nhiều lỗi", cancelled, failed);
						return;
					}
				}
			}
		}
		while (ids.size() == BATCH_SIZE);
		if (cancelled + failed > 0) {
			log.info("order.expiry cancelled={} failed={}", cancelled, failed);
		}
	}

}
