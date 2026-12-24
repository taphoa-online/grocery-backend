package com.grocery.cart;

import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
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
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Job dọn giỏ quá hạn: gọi trực tiếp vì lịch chạy bị tắt trong test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class CartCleanupIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	CartCleanupJob job;

	@Autowired
	PlatformTransactionManager transactionManager;

	CartTestData data;

	CartClient client;

	long coca;

	@BeforeEach
	void setUp() {
		data = new CartTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		data.products.product("pepsi", category, true, 10);
		client = new CartClient(env.getProperty("local.server.port"));
	}

	@AfterEach
	void tearDown() {
		clock.reset();
		data.clear();
	}

	/** Chèn nhanh giỏ quá hạn, mỗi giỏ có cả hai sản phẩm. */
	private void expiredCarts(int count) {
		jdbc.update("""
				insert into cart (token_hash, expires_at, created_at, updated_at)
				select lpad(to_hex(n), 64, '0'), now() - interval '1 day', now() - interval '31 days', now()
				from generate_series(1, ?) n
				""", count);
		jdbc.update("""
				insert into cart_item (cart_id, product_id, quantity, price_when_added, created_at, updated_at)
				select c.id, p.id, 1, 10000, now(), now() from cart c cross join product p
				where c.expires_at < now()
				""");
	}

	@Test
	void deletesOnlyExpiredCartsWithTheirItems(CapturedOutput output) {
		client.add("coca", 1);
		expiredCarts(3);

		job.cleanup();

		assertThat(data.count("cart")).isEqualTo(1);
		assertThat(data.count("cart_item")).isEqualTo(1);
		assertThat(CartIT.slugs(client.get())).containsExactly("coca");
		assertThat(output).contains("cart.cleanup deleted=3 failed=0");
	}

	@Test
	void expiresExactlyAtTheDeadlineAndRunningAgainIsHarmless() {
		client.add("coca", 1);
		clock.advance(Duration.ofDays(30).minusMinutes(1));
		job.cleanup();
		assertThat(data.count("cart")).isEqualTo(1);

		clock.advance(Duration.ofMinutes(1));
		job.cleanup();
		job.cleanup();
		assertThat(data.count("cart")).isZero();
		assertThat(data.products.count()).as("sản phẩm không bị đụng tới").isEqualTo(2);
	}

	@Test
	void handlesMoreThanOneBatch() {
		expiredCarts(CartCleanupJob.BATCH_SIZE + 5);

		job.cleanup();

		assertThat(data.count("cart")).isZero();
	}

	/** Khách gia hạn đúng lúc job đang xoá: job chờ rồi phải giữ giỏ lại. */
	@Test
	void cartExtendedWhileJobIsWaitingSurvives() {
		expiredCarts(1);
		CompletableFuture<Void> cleanup = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.update("update cart set expires_at = now() + interval '30 days'");
			CompletableFuture<Void> pending = CompletableFuture.runAsync(job::cleanup);
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("job phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		cleanup.orTimeout(30, TimeUnit.SECONDS).join();
		assertThat(data.count("cart")).isEqualTo(1);
	}

	@RepeatedTest(5)
	void deletingProductDuringCleanupNeverDeadlocks(CapturedOutput output) {
		expiredCarts(300);
		HttpApi cms = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();

		CompletableFuture<Void> cleanup = CompletableFuture.runAsync(job::cleanup);
		List<Response> deletions = List.of(cms.delete("/api/admin/products/" + coca),
				cms.delete("/api/admin/products/" + (coca + 1)));
		cleanup.orTimeout(30, TimeUnit.SECONDS).join();

		deletions.forEach(r -> r.assertStatus(204));
		assertThat(data.count("cart")).isZero();
		assertThat(output).doesNotContain("cart.cleanup.failed");
	}

}
