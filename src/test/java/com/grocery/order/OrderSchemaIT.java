package com.grocery.order;

import com.grocery.order.Order.Money;
import com.grocery.order.domain.OrderActor;
import com.grocery.order.domain.OrderEvent;
import com.grocery.order.domain.OrderStatus;
import com.grocery.order.domain.PaymentMethod;
import com.grocery.order.domain.PaymentStatus;
import com.grocery.support.HttpApi;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ràng buộc của bốn bảng đơn hàng (V7) và việc chặn xoá sản phẩm đã có đơn. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderSchemaIT {

	private static final Instant NOW = Instant.parse("2026-12-24T08:00:00Z");

	private static final Money MONEY = new Money(20_000, 0, 5_000, 25_000);

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Autowired
	OrderRepository orders;

	@Autowired
	OrderItemRepository items;

	@Autowired
	PaymentRepository payments;

	@Autowired
	OrderStatusHistoryRepository history;

	OrderTestData data;

	HttpApi cms;

	long coca;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		coca = data.products.product("coca", data.products.category("do-uong", null, true), true, 10);
		cms = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
	}

	private long order(String code) {
		return orders.saveAndFlush(OrderTestData.order(code, MONEY)).getId();
	}

	private void addCoca(long orderId, long price, int quantity) {
		items.saveAndFlush(new OrderItem(orderId, coca, "Coca", "COCA", "lon", price, quantity));
	}

	private Response deleteCoca() {
		return cms.delete("/api/admin/products/" + coca);
	}

	@Test
	void fullOrderIsStored() {
		long id = order("DH23456789");
		addCoca(id, 10_000, 2);
		payments.saveAndFlush(new Payment(id, PaymentMethod.BANK_TRANSFER, 25_000, NOW));
		history.saveAndFlush(new OrderStatusHistory(id, OrderEvent.PLACED, null, OrderStatus.PENDING,
				PaymentStatus.PENDING, OrderActor.CUSTOMER, null, null, NOW));

		assertThat(jdbc.queryForMap("select status, grand_total, version from orders where id = ?", id))
			.containsEntry("status", "PENDING")
			.containsEntry("grand_total", 25_000L)
			.containsEntry("version", 0L);
		assertThat(jdbc.queryForObject("select line_total from order_item", Long.class)).isEqualTo(20_000);
	}

	@Test
	void orderedProductCannotBeDeletedEvenWhenOrderIsCancelled() {
		addCoca(order("DH23456789"), 10_000, 1);
		jdbc.update("update orders set status = 'CANCELLED'");

		Response r = deleteCoca().assertProblem(409, "PRODUCT_IN_USE");

		assertThat(r.json().get("detail").asString()).contains("hãy ẩn sản phẩm");
		assertThat(data.products.count()).isEqualTo(1);
	}

	@Test
	void productWithoutOrdersCanStillBeDeleted() {
		order("DH23456789");

		deleteCoca().assertStatus(204);
	}

	/** Đơn đang đặt dở, chưa commit: xoá phải chờ rồi báo đã có đơn, không phải lỗi khoá ngoại. */
	@Test
	void deletionWaitsForUncommittedOrder() {
		CompletableFuture<Response> deletion = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.queryForObject("select id from product where id = ? for key share", Long.class, coca);
			addCoca(order("DH23456789"), 10_000, 1);
			CompletableFuture<Response> pending = CompletableFuture.supplyAsync(this::deleteCoca);
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("xoá phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		deletion.orTimeout(30, TimeUnit.SECONDS).join().assertProblem(409, "PRODUCT_IN_USE");
	}

	@Test
	void invalidOrdersAreRejected() {
		order("DH23456789");

		assertViolates("uq_orders_code", () -> order("DH23456789"));
		assertViolates("ck_orders_code_format", () -> order("DH2345678O"));
		assertViolates("ck_orders_grand_total",
				() -> orders.saveAndFlush(OrderTestData.order("DHAAAAAAAA", new Money(20_000, 0, 5_000, 20_000))));
		assertViolates("ck_orders_money",
				() -> orders.saveAndFlush(OrderTestData.order("DHAAAAAAAA", new Money(10_000, 20_000, 10_000, 0))));
		assertViolates("ck_orders_phone_format", () -> jdbc.update("update orders set phone = '0281234567'"));
		assertViolates("ck_orders_status", () -> jdbc.update("update orders set status = 'LOST'"));
	}

	@Test
	void invalidItemsAndHistoryAreRejected() {
		long id = order("DH23456789");
		addCoca(id, 10_000, 2);

		assertViolates("uq_order_item_product", () -> addCoca(id, 10_000, 1));
		assertViolates("ck_order_item_line_total", () -> jdbc.update("update order_item set line_total = 1"));
		assertViolates("ck_order_history_admin", () -> history.saveAndFlush(new OrderStatusHistory(id,
				OrderEvent.CONFIRMED, OrderStatus.PENDING, OrderStatus.CONFIRMED, PaymentStatus.PENDING,
				OrderActor.ADMIN, null, null, NOW)));
		assertViolates("fk_order_item_order", () -> jdbc.update("delete from orders"));
	}

	private static void assertViolates(String constraint, Runnable write) {
		assertThatThrownBy(write::run).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining(constraint);
	}

}
