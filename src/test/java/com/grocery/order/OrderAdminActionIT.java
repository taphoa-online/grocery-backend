package com.grocery.order;

import com.grocery.support.Concurrently;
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
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Cửa hàng xử lý đơn: chuyển trạng thái, nhận và hoàn tiền; hai người cùng thao tác không làm sai tồn. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class OrderAdminActionIT {

	private static final String ORDER = "/api/admin/orders/1";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	OrderExpiryJob job;

	OrderTestData data;

	OrderClient client;

	HttpApi cms;

	long coca;

	@BeforeEach
	void setUp() {
		String port = env.getProperty("local.server.port");
		data = new OrderTestData(jdbc);
		data.clear();
		coca = data.products.product("coca", data.products.category("do-uong", null, true), true, 10);
		client = new OrderClient(port, "0901234567");
		cms = new HttpApi(port).loginAsAdmin();
	}

	@AfterEach
	void tearDown() {
		clock.reset();
		data.clear();
	}

	private Response status(String status, String reason, long version) {
		return cms.put(ORDER + "/status", "{\"status\":\"%s\",\"reason\":%s,\"version\":%d}".formatted(status,
				HttpApi.JSON.writeValueAsString(reason), version));
	}

	private Response payment(String status, String reference, long version) {
		return cms.put(ORDER + "/payment", "{\"status\":\"%s\",\"reference\":%s,\"version\":%d}".formatted(status,
				HttpApi.JSON.writeValueAsString(reference), version));
	}

	private static JsonNode lastEvent(JsonNode order) {
		return order.get("history").get(order.get("history").size() - 1);
	}

	@Test
	void codOrderFromConfirmationToCompletion() {
		String code = client.add("coca", 2).placed("COD");

		JsonNode confirmed = status("CONFIRMED", null, 0).assertStatus(200).json();
		assertThat(confirmed.get("version").asLong()).isEqualTo(1);
		assertThat(confirmed.get("allowedActions").toString()).isEqualTo("[\"SHIP\",\"CANCEL\"]");
		assertThat(lastEvent(confirmed).get("adminName").asString()).isEqualTo("Quản trị test");
		status("SHIPPING", null, 1).assertStatus(200);
		JsonNode completed = status("COMPLETED", null, 2).assertStatus(200).json();

		assertThat(completed.get("payment").get("status").asString()).as("giao xong là đã thu tiền").isEqualTo("SUCCEEDED");
		assertThat(completed.get("payment").get("paidAt").isNull()).isFalse();
		assertThat(completed.get("allowedActions").size()).isZero();
		assertThat(data.stock(coca)).isEqualTo(8);
		JsonNode seen = client.lookup(code).json();
		assertThat(seen.get("status").asString()).isEqualTo("COMPLETED");
		assertThat(seen.get("history").size()).isEqualTo(4);
	}

	@Test
	void receivingTransferConfirmsTheOrder() {
		String code = client.add("coca", 2).placed("BANK_TRANSFER");
		status("CONFIRMED", null, 0).assertProblem(409, "ORDER_INVALID_TRANSITION");

		JsonNode paid = payment("SUCCEEDED", " FT24 001 ", 0).assertStatus(200).json();

		assertThat(paid.get("status").asString()).isEqualTo("CONFIRMED");
		assertThat(paid.get("payment").get("reference").asString()).isEqualTo("FT24 001");
		String paidAt = paid.get("payment").get("paidAt").asString();
		assertThat(client.lookup(code).json().get("bankTransfer").isNull()).isTrue();
		clock.advance(Duration.ofDays(2));
		job.cancelOverdue();
		cms = cms.loginAsAdmin();
		status("SHIPPING", null, 1).assertStatus(200);
		assertThat(status("COMPLETED", null, 2).assertStatus(200).json().get("payment").get("paidAt").asString())
			.as("giao xong không đổi giờ nhận tiền")
			.isEqualTo(paidAt);
	}

	@Test
	void cancellingPaidOrderThenRefunding() {
		String code = client.add("coca", 2).placed("BANK_TRANSFER");
		payment("SUCCEEDED", "FT1", 0).assertStatus(200);
		payment("REFUNDED", "FT2", 1).assertProblem(409, "ORDER_INVALID_TRANSITION");

		JsonNode cancelled = status("CANCELLED", "Hết hàng trong kho", 1).assertStatus(200).json();
		assertThat(cancelled.get("needsRefund").asBoolean()).isTrue();
		assertThat(cancelled.get("allowedActions").toString()).isEqualTo("[\"REFUND\"]");
		assertThat(lastEvent(cancelled).get("reason").asString()).isEqualTo("Hết hàng trong kho");
		assertThat(data.stock(coca)).isEqualTo(10);

		JsonNode refunded = payment("REFUNDED", "FT2", 2).assertStatus(200).json();
		assertThat(refunded.get("needsRefund").asBoolean()).isFalse();
		assertThat(refunded.get("payment").get("refundedAt").isNull()).isFalse();
		assertThat(refunded.get("payment").get("reference").asString()).as("mã lần nhận tiền còn nguyên").isEqualTo("FT1");
		assertThat(lastEvent(refunded).get("reason").asString()).isEqualTo("FT2");
		payment("REFUNDED", "FT2", 3).assertProblem(409, "ORDER_INVALID_TRANSITION");
		assertThat(data.stock(coca)).isEqualTo(10);
		assertThat(client.lookup(code).body()).as("khách không thấy lý do nội bộ")
			.doesNotContain("Hết hàng trong kho", "FT1", "FT2", "Quản trị test");
	}

	@Test
	void moneyArrivingAfterExpiryNeedsRefund() {
		client.add("coca", 2).placed("BANK_TRANSFER");
		clock.advance(Duration.ofHours(24));
		job.cancelOverdue();
		cms = cms.loginAsAdmin();

		JsonNode late = payment("SUCCEEDED", "FT9", 1).assertStatus(200).json();

		assertThat(late.get("status").asString()).isEqualTo("CANCELLED");
		assertThat(late.get("needsRefund").asBoolean()).isTrue();
		assertThat(data.stock(coca)).as("tồn chỉ hoàn một lần").isEqualTo(10);
	}

	@Test
	void undeliveredOrderReturnsStock() {
		client.add("coca", 2).placed("COD");
		status("CONFIRMED", null, 0).assertStatus(200);
		status("SHIPPING", null, 1).assertStatus(200);

		assertThat(status("CANCELLED", "Khách không nhận", 2).assertStatus(200).json().get("payment").get("status")
			.asString()).isEqualTo("FAILED");

		assertThat(data.stock(coca)).isEqualTo(10);
	}

	@Test
	void rejectedRequests() {
		client.add("coca", 2).placed("COD");

		assertThat(status("CANCELLED", "  ", 0).assertProblem(400, "VALIDATION_FAILED").errorFields())
			.containsExactly("reason");
		assertThat(cms.put(ORDER + "/status", "{}").assertProblem(400, "VALIDATION_FAILED").errorFields())
			.containsExactlyInAnyOrder("status", "version");
		assertThat(payment("SUCCEEDED", "x".repeat(101), 0).assertProblem(400, "VALIDATION_FAILED").errorFields())
			.containsExactly("reference");
		status("CANCELLED", "a\u0000b", 0).assertProblem(400, "VALIDATION_FAILED");
		status("CONFIRMED", null, 7).assertProblem(409, "ORDER_VERSION_CONFLICT");
		status("PENDING", null, 0).assertProblem(409, "ORDER_INVALID_TRANSITION");
		status("COMPLETED", null, 0).assertProblem(409, "ORDER_INVALID_TRANSITION");
		payment("SUCCEEDED", null, 0).assertProblem(409, "ORDER_INVALID_TRANSITION");
		payment("FAILED", null, 0).assertProblem(409, "ORDER_INVALID_TRANSITION");
		cms.put("/api/admin/orders/99/status", "{\"status\":\"CONFIRMED\",\"version\":0}")
			.assertProblem(404, "ORDER_NOT_FOUND");

		assertThat(cms.get(ORDER).json().get("version").asLong()).isZero();
		assertThat(data.count("order_status_history")).isEqualTo(1);
	}

	@RepeatedTest(3)
	void twoAdminsActingTogether() throws Exception {
		client.add("coca", 2).placed("COD");

		List<Response> r = Concurrently.run(List.of(() -> status("CONFIRMED", null, 0),
				() -> status("CANCELLED", "Trùng đơn", 0), () -> status("CANCELLED", "Trùng đơn", 0)));

		assertThat(r).filteredOn(x -> x.status() == 200).hasSize(1);
		r.stream().filter(x -> x.status() != 200).forEach(x -> x.assertProblem(409, "ORDER_VERSION_CONFLICT"));
		assertThat(data.stock(coca)).isEqualTo(r.getFirst().status() == 200 ? 8 : 10);
	}

	@RepeatedTest(3)
	void customerCancelsWhileShopConfirms() throws Exception {
		String code = client.add("coca", 2).placed("COD");

		List<Response> r = Concurrently.run(List.of(() -> status("CONFIRMED", null, 0), () -> client.cancel(code)));

		if (r.getFirst().status() == 200) {
			r.getLast().assertProblem(409, "ORDER_CANNOT_CANCEL");
			assertThat(data.stock(coca)).isEqualTo(8);
		}
		else {
			r.getFirst().assertProblem(409, "ORDER_VERSION_CONFLICT");
			r.getLast().assertStatus(200);
			assertThat(data.stock(coca)).isEqualTo(10);
		}
	}

	@Test
	void logSaysWhoActedButNotForWhom(CapturedOutput output) {
		client.add("coca", 2).placed("COD");
		status("CANCELLED", "Khách Nguyễn Văn Khách đổi ý", 0).assertStatus(200);

		assertThat(output).containsPattern("order.changed orderId=1 .*actor=ADMIN adminId=\\d+")
			.doesNotContain("Nguyễn Văn Khách", "0901234567", "đổi ý");
	}

}
