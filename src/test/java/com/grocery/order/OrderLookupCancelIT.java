package com.grocery.order;

import com.grocery.support.Concurrently;
import com.grocery.support.HttpApi.Response;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Khách tra cứu và huỷ đơn: cần đúng cả mã lẫn số điện thoại, tồn chỉ hoàn đúng một lần. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderLookupCancelIT {

	private static final String PHONE = "0901234567";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	OrderTestData data;

	OrderClient client;

	long coca;

	long pepsi;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		coca = data.products.product("coca", category, true, 10);
		pepsi = data.products.product("pepsi", category, true, 10);
		client = newClient(PHONE);
	}

	private OrderClient newClient(String phone) {
		return new OrderClient(env.getProperty("local.server.port"), phone);
	}

	@Test
	void lookupAcceptsTheWayCustomersType() {
		String code = client.add("coca", 2).placed("COD");

		assertThat(client.lookup(code).assertStatus(200).json().get("grandTotal").asLong()).isEqualTo(40_000);
		newClient("+84 90 123 4567").lookup(code.toLowerCase()).assertStatus(200);
	}

	@Test
	void wrongCodeAndWrongPhoneLookTheSame() {
		String code = client.add("coca", 2).placed("COD");
		OrderClient stranger = newClient("0907654321");

		List<Response> wrong = List.of(stranger.lookup(code), client.lookup("DH22222222"), client.lookup("khong-phai-ma"),
				client.lookup("%27%20or%201=1"), stranger.cancel(code), client.cancel("DH22222222"));

		wrong.forEach(r -> r.assertProblem(404, "ORDER_NOT_FOUND"));
		assertThat(wrong).extracting(r -> r.json().get("detail").asString()).containsOnly("Không tìm thấy đơn hàng");
		client.send("POST", OrderClient.ORDERS + "/" + code + "/lookup", "{\"phone\":\"123\"}")
			.assertProblem(400, "VALIDATION_FAILED");
		assertThat(client.lookup(code).json().get("status").asString()).isEqualTo("PENDING");
	}

	@Test
	void cancellingReturnsStockOnce() {
		String code = client.add("coca", 2).add("pepsi", 3).placed("BANK_TRANSFER");
		jdbc.update("update product set visible = false where id = ?", pepsi);

		JsonNode order = client.cancel(code).assertStatus(200).json();

		assertThat(order.get("status").asString()).isEqualTo("CANCELLED");
		assertThat(order.get("paymentStatus").asString()).isEqualTo("FAILED");
		assertThat(order.get("canCancel").asBoolean()).isFalse();
		assertThat(order.get("bankTransfer").isNull()).isTrue();
		assertThat(order.get("history").size()).isEqualTo(2);
		client.cancel(code).assertStatus(200);
		assertThat(data.stock(coca)).isEqualTo(10);
		assertThat(data.stock(pepsi)).as("sản phẩm đang ẩn cũng được hoàn").isEqualTo(10);
		assertThat(data.count("order_status_history")).isEqualTo(2);
	}

	@Test
	void confirmedOrderCannotBeCancelledByCustomer() {
		String code = client.add("coca", 2).placed("COD");
		jdbc.update("update orders set status = 'CONFIRMED'");

		client.cancel(code).assertProblem(409, "ORDER_CANNOT_CANCEL");

		assertThat(client.lookup(code).json().get("canCancel").asBoolean()).isFalse();
		assertThat(data.stock(coca)).isEqualTo(8);
	}

	@Test
	void cancelledOrderFreesTheLimitOfPendingOrders() {
		String first = client.add("coca", 1).placed("COD");
		client.add("coca", 1).placed("COD");
		client.add("coca", 1).placed("COD");
		client.add("coca", 1).place("COD").assertProblem(422, "ORDER_OPEN_LIMIT_REACHED");

		client.cancel(first).assertStatus(200);

		client.placed("COD");
	}

	@RepeatedTest(3)
	void cancellingManyTimesAtOnceReturnsStockOnce() throws Exception {
		String code = client.add("coca", 2).placed("COD");

		Concurrently.run(Collections.nCopies(6, () -> client.cancel(code))).forEach(r -> r.assertStatus(200));

		assertThat(data.stock(coca)).isEqualTo(10);
		assertThat(data.count("order_status_history")).isEqualTo(2);
	}

	/** Cửa hàng xác nhận đúng lúc khách bấm huỷ: huỷ phải chờ rồi bị từ chối. */
	@Test
	void cancelWaitsForConfirmationInProgress() {
		String code = client.add("coca", 2).placed("COD");
		CompletableFuture<Response> cancel = new TransactionTemplate(transactionManager).execute(tx -> {
			jdbc.update("update orders set status = 'CONFIRMED', version = version + 1");
			CompletableFuture<Response> pending = CompletableFuture.supplyAsync(() -> client.cancel(code));
			assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).as("huỷ phải đang chờ")
				.isInstanceOf(TimeoutException.class);
			return pending;
		});

		cancel.orTimeout(30, TimeUnit.SECONDS).join().assertProblem(409, "ORDER_CANNOT_CANCEL");
		assertThat(data.stock(coca)).isEqualTo(8);
	}

}
