package com.grocery.product;

import com.grocery.product.domain.SellableProduct;
import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Trừ / hoàn tồn cho đơn hàng: không bán quá, không khoá chéo, không đè lên số quản trị viên đang sửa. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ProductOrderStockIT {

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ProductService service;

	TransactionTemplate tx;

	ProductTestData data;

	long coca;

	long pepsi;

	@Autowired
	void setTransactionManager(PlatformTransactionManager transactionManager) {
		tx = new TransactionTemplate(transactionManager);
	}

	@BeforeEach
	void setUp() {
		data = new ProductTestData(jdbc);
		data.clear();
		long category = data.category("do-uong", null, true);
		coca = data.product("coca", category, true, 5);
		pepsi = data.product("pepsi", category, false, 50);
	}

	private int stock(long id) {
		return jdbc.queryForObject("select quantity from inventory where product_id = ?", Integer.class, id);
	}

	/** Như đặt đơn: khoá → kiểm → trừ. {@code false} nếu không đủ hàng. */
	private boolean buy(Map<Long, Integer> quantities) {
		return tx.execute(s -> {
			Map<Long, SellableProduct> locked = service.lockForOrder(quantities.keySet());
			boolean enough = quantities.entrySet().stream().allMatch(e -> locked.get(e.getKey()).stock() >= e.getValue());
			if (enough) {
				service.takeStock(quantities);
			}
			return enough;
		});
	}

	private static List<Boolean> together(List<Callable<Boolean>> tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<Boolean>> futures = new ArrayList<>();
			tasks.forEach(t -> futures.add(pool.submit(() -> {
				start.await();
				return t.call();
			})));
			start.countDown();
			List<Boolean> out = new ArrayList<>();
			for (Future<Boolean> f : futures) {
				out.add(f.get(30, TimeUnit.SECONDS));
			}
			return out;
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void takeAndGiveBack() {
		buy(Map.of(coca, 2, pepsi, 10));
		assertThat(stock(coca)).isEqualTo(3);
		assertThat(stock(pepsi)).isEqualTo(40);

		tx.executeWithoutResult(s -> service.giveBackStock(Map.of(coca, 2, pepsi, 10)));
		assertThat(stock(coca)).isEqualTo(5);
		assertThat(stock(pepsi)).isEqualTo(50);
	}

	@Test
	void lockedViewHasSkuAndSkipsUnknownProducts() {
		Map<Long, SellableProduct> locked = tx.execute(s -> service.lockForOrder(List.of(coca, 999L)));

		assertThat(locked).containsOnlyKeys(coca);
		assertThat(locked.get(coca).sku()).isEqualTo("COCA");
	}

	@Test
	void takingMoreThanStockChangesNothing() {
		assertThatThrownBy(() -> tx.executeWithoutResult(s -> service.takeStock(Map.of(coca, 6, pepsi, 1))))
			.isInstanceOf(IllegalStateException.class);

		assertThat(stock(coca)).isEqualTo(5);
		assertThat(stock(pepsi)).isEqualTo(50);
	}

	@Test
	void giveBackNeverExceedsColumnLimit() {
		jdbc.update("update inventory set quantity = 1000000 where product_id = ?", coca);

		tx.executeWithoutResult(s -> service.giveBackStock(Map.of(coca, 3)));

		assertThat(stock(coca)).isEqualTo(1_000_000);
	}

	@Test
	void requiresCallersTransaction() {
		assertThatThrownBy(() -> service.lockForOrder(List.of(coca)))
			.isInstanceOf(IllegalTransactionStateException.class);
		assertThatThrownBy(() -> service.takeStock(Map.of(coca, 1)))
			.isInstanceOf(IllegalTransactionStateException.class);
		assertThatThrownBy(() -> service.giveBackStock(Map.of(coca, 1)))
			.isInstanceOf(IllegalTransactionStateException.class);
	}

	/** Quản trị viên mở form lúc tồn 5, khách mua 2: lưu form phải báo tải lại, không đè mất 2 món vừa bán. */
	@Test
	void openStockFormIsToldToReload() {
		buy(Map.of(coca, 2));

		new HttpApi(env.getProperty("local.server.port")).loginAsAdmin()
			.put("/api/admin/products/" + coca + "/stock", "{\"quantity\":100,\"version\":0}")
			.assertProblem(409, "PRODUCT_STOCK_CONFLICT");
		assertThat(stock(coca)).isEqualTo(3);
	}

	@Test
	void twentyBuyersFightForFiveUnits() throws Exception {
		List<Boolean> bought = together(
				LongStream.range(0, 20).<Callable<Boolean>>mapToObj(i -> () -> buy(Map.of(coca, 1)))
					.toList());

		assertThat(bought).filteredOn(b -> b).hasSize(5);
		assertThat(stock(coca)).isZero();
	}

	/** Danh sách món ngược thứ tự nhau, vừa mua vừa hoàn: không được khoá chéo. */
	@RepeatedTest(5)
	void oppositeOrdersNeverDeadlock() throws Exception {
		jdbc.update("update inventory set quantity = 1000");
		Map<Long, Integer> forward = new LinkedHashMap<>();
		forward.put(coca, 1);
		forward.put(pepsi, 1);
		Map<Long, Integer> backward = new LinkedHashMap<>();
		backward.put(pepsi, 1);
		backward.put(coca, 1);

		List<Callable<Boolean>> tasks = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			tasks.add(() -> buy(forward));
			tasks.add(() -> buy(backward));
			tasks.add(() -> tx.execute(s -> {
				service.giveBackStock(backward);
				return true;
			}));
		}

		assertThat(together(tasks)).hasSize(12).containsOnly(true);
		assertThat(stock(coca)).isEqualTo(1000 - 8 + 4);
		assertThat(stock(pepsi)).isEqualTo(1000 - 8 + 4);
	}

}
