package com.grocery.order;

import com.grocery.support.MutableClock;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Job tự huỷ đơn chuyển khoản quá hạn: gọi trực tiếp vì lịch chạy bị tắt trong test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class OrderExpiryIT {

	private static final Duration ALMOST = Duration.ofHours(24).minusMinutes(1);

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	OrderExpiryJob job;

	@Autowired
	PlatformTransactionManager transactionManager;

	OrderTestData data;

	long coca;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		coca = data.products.product("coca", data.products.category("do-uong", null, true), true, 500);
	}

	@AfterEach
	void tearDown() {
		clock.reset();
		data.clear();
	}

	private OrderClient newClient(int n) {
		return new OrderClient(env.getProperty("local.server.port"), "09%08d".formatted(n));
	}

	/** Chèn nhanh đơn chuyển khoản quá hạn, mỗi đơn 1 coca. */
	private void overdueOrders(int count) {
		jdbc.update("""
				insert into orders (code, status, recipient_name, phone, address_line, ward, province, subtotal,
				                    shipping_fee, grand_total, payment_due_at, idempotency_key, search_text, created_at,
				                    updated_at)
				select 'DH' || translate(lpad(n::text, 8, '0'), '0123456789', 'ABCDEFGHJK'), 'PENDING', 'A', '0901234567',
				       'x', 'x', 'x', 10000, 0, 10000, now() - interval '1 hour', gen_random_uuid(), 'x', now(), now()
				from generate_series(1, ?) n
				""", count);
		jdbc.update("""
				insert into order_item (order_id, product_id, product_name, sku, unit, unit_price, quantity, line_total)
				select id, ?, 'Coca', 'COCA', 'lon', 10000, 1, 10000 from orders
				""", coca);
		jdbc.update("""
				insert into payment (order_id, method, status, amount, created_at, updated_at)
				select id, 'BANK_TRANSFER', 'PENDING', 10000, now(), now() from orders
				""");
	}

	private long cancelled() {
		return jdbc.queryForObject("select count(*) from orders where status = 'CANCELLED'", Long.class);
	}

	@Test
	void cancelsTransferOrdersExactlyAtTheDeadline(CapturedOutput output) {
		OrderClient transfer = newClient(1).add("coca", 2);
		String overdue = transfer.placed("BANK_TRANSFER");
		OrderClient cod = newClient(2).add("coca", 3);
		String codCode = cod.placed("COD");

		clock.advance(ALMOST);
		job.cancelOverdue();
		assertThat(cancelled()).isZero();

		clock.advance(Duration.ofMinutes(1));
		job.cancelOverdue();
		job.cancelOverdue();

		assertThat(transfer.lookup(overdue).json().get("status").asString()).isEqualTo("CANCELLED");
		assertThat(transfer.lookup(overdue).json().get("paymentStatus").asString()).isEqualTo("FAILED");
		assertThat(cod.lookup(codCode).json().get("status").asString()).as("COD không có hạn").isEqualTo("PENDING");
		assertThat(data.stock(coca)).isEqualTo(497);
		assertThat(jdbc.queryForObject("select actor from order_status_history where event = 'CANCELLED'",
				String.class))
			.isEqualTo("SYSTEM");
		assertThat(output).contains("order.expiry cancelled=1 failed=0");
	}

	@Test
	void handlesMoreThanOneBatch() {
		overdueOrders(OrderExpiryJob.BATCH_SIZE + 5);
		long total = OrderExpiryJob.BATCH_SIZE + 5;

		job.cancelOverdue();

		assertThat(cancelled()).isEqualTo(total);
		assertThat(data.stock(coca)).isEqualTo(500 + total);
	}

	/** Cửa hàng xác nhận đã nhận tiền đúng lúc job chạy: job chờ rồi phải giữ đơn. */
	@Test
	void paymentConfirmedWhileJobIsWaitingSurvives() {
		overdueOrders(1);
		CompletableFuture<Void> run = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.update("update orders set status = 'CONFIRMED', version = version + 1");
			jdbc.update("update payment set status = 'SUCCEEDED'");
			CompletableFuture<Void> pending = CompletableFuture.runAsync(job::cancelOverdue);
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("job phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		run.orTimeout(30, TimeUnit.SECONDS).join();
		assertThat(cancelled()).isZero();
		assertThat(data.stock(coca)).isEqualTo(500);
	}

	/** Một đơn hỏng dữ liệu (thiếu dòng thanh toán) không được chặn các đơn sau. */
	@Test
	void brokenOrderDoesNotStopTheOthers(CapturedOutput output) {
		overdueOrders(3);
		jdbc.update("delete from payment where order_id = 1");

		job.cancelOverdue();

		assertThat(cancelled()).isEqualTo(2);
		assertThat(output).contains("order.expiry.failed orderId=1", "order.expiry cancelled=2 failed=1");
	}

	@RepeatedTest(3)
	void twoServersRunningTogetherReturnStockOnce() {
		overdueOrders(30);

		CompletableFuture<Void> other = CompletableFuture.runAsync(job::cancelOverdue);
		job.cancelOverdue();
		other.orTimeout(30, TimeUnit.SECONDS).join();

		assertThat(cancelled()).isEqualTo(30);
		assertThat(data.stock(coca)).isEqualTo(530);
		assertThat(data.count("order_status_history")).isEqualTo(30);
	}

}
