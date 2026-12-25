package com.grocery.order;

import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Danh sách và chi tiết đơn ở CMS: lọc, tìm, phân trang, đủ thông tin, nhanh với 10.000 đơn. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class OrderAdminListIT {

	private static final String LIST = "/api/admin/orders";

	@Autowired
	Environment env;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	OrderTestData data;

	HttpApi cms;

	@BeforeEach
	void setUp() {
		data = new OrderTestData(jdbc);
		data.clear();
		long category = data.products.category("do-uong", null, true);
		data.products.product("coca", category, true, 100);
		data.products.product("pepsi", category, true, 100);
		cms = new HttpApi(env.getProperty("local.server.port")).loginAsAdmin();
	}

	private OrderClient newClient(int n) {
		return new OrderClient(env.getProperty("local.server.port"), "09%08d".formatted(n));
	}

	/** Mã các đơn trả về, đúng thứ tự. */
	private List<String> codes(String query) {
		List<String> out = new ArrayList<>();
		cms.get(LIST + query).assertStatus(200).json().get("items").forEach(i -> out.add(i.get("code").asString()));
		return out;
	}

	private static String q(String keyword) {
		return "?q=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8);
	}

	@Test
	void newestFirstWithPaging() {
		String a = newClient(1).add("coca", 1).placed("COD");
		String b = newClient(2).add("coca", 1).placed("BANK_TRANSFER");
		String c = newClient(3).add("coca", 1).placed("COD");

		assertThat(codes("")).containsExactly(c, b, a);
		assertThat(codes("?size=2&page=2")).containsExactly(a);
		JsonNode page = cms.get(LIST + "?size=2").json();
		assertThat(page.get("totalItems").asLong()).isEqualTo(3);
		JsonNode item = page.get("items").get(1);
		assertThat(item.get("paymentMethod").asString()).isEqualTo("BANK_TRANSFER");
		assertThat(item.get("phone").asString()).isEqualTo("0900000002");
		assertThat(item.get("grandTotal").asLong()).isEqualTo(30_000);
		assertThat(item.get("needsRefund").asBoolean()).isFalse();
		assertThat(item.get("paymentDueAt").isNull()).isFalse();
	}

	@Test
	void filters() {
		String pending = newClient(1).add("coca", 1).placed("COD");
		String refund = newClient(2).add("coca", 1).placed("BANK_TRANSFER");
		jdbc.update("update orders set status = 'CANCELLED' where code = ?", refund);
		jdbc.update("update payment set status = 'SUCCEEDED' where method = 'BANK_TRANSFER'");

		assertThat(codes("?status=PENDING")).containsExactly(pending);
		assertThat(codes("?status=SHIPPING")).isEmpty();
		assertThat(codes("?status=CANCELLED&paymentStatus=SUCCEEDED")).as("cần hoàn tiền").containsExactly(refund);
		assertThat(cms.get(LIST + "?paymentStatus=SUCCEEDED").json().get("items").get(0).get("needsRefund").asBoolean())
			.isTrue();
	}

	@Test
	void searchByCodePhoneOrName() {
		String code = newClient(12345678).add("coca", 1).placed("COD");
		newClient(2).add("coca", 1).placed("COD");
		jdbc.update("update orders set recipient_name = 'Trần Thị Đào', search_text = ? where code = ?",
				code.toLowerCase() + "\n0912345678\ntran thi dao", code);

		for (String keyword : List.of(code, code.toLowerCase().substring(3), "0912345678", "+84 912 345 678", "5678",
				"thi dao", "Thị Đào")) {
			assertThat(codes(q(keyword))).as(keyword).containsExactly(code);
		}
		assertThat(codes(q("khong co ai"))).isEmpty();
		assertThat(codes(q("%"))).isEmpty();
		assertThat(codes("?q=%00")).hasSize(2);
	}

	/** 23:30 ngày 24/12 giờ Việt Nam là 16:30 UTC; 0:30 ngày 25/12 là 17:30 UTC ngày 24/12. */
	@Test
	void daysFollowVietnamTime() {
		String evening = newClient(1).add("coca", 1).placed("COD");
		String midnight = newClient(2).add("coca", 1).placed("COD");
		jdbc.update("update orders set created_at = '2026-12-24T16:30:00Z' where code = ?", evening);
		jdbc.update("update orders set created_at = '2026-12-24T17:30:00Z' where code = ?", midnight);

		assertThat(codes("?from=2026-12-24&to=2026-12-24")).containsExactly(evening);
		assertThat(codes("?from=2026-12-25")).containsExactly(midnight);
		assertThat(codes("?to=2026-12-25")).containsExactly(midnight, evening);
		assertThat(codes("?from=2026-12-26&to=2026-12-24")).isEmpty();
		assertThat(codes("?from=0001-01-01&to=9999-12-31")).hasSize(2);
		assertThat(codes("?to=%2B999999999-12-31")).hasSize(2);
	}

	@Test
	void invalidParameters() {
		for (String query : List.of("?status=LOST", "?paymentStatus=x", "?from=24-12-2026", "?size=101", "?page=0",
				"?q=" + "x".repeat(101))) {
			cms.get(LIST + query).assertProblem(400, "VALIDATION_FAILED");
		}
		cms.get(LIST + "/999").assertProblem(404, "ORDER_NOT_FOUND");
		cms.get(LIST + "/abc").assertProblem(400, "VALIDATION_FAILED");
	}

	@Test
	void detailHasEverythingTheShopNeeds() {
		newClient(1).add("coca", 2).add("pepsi", 1).placed("BANK_TRANSFER");

		JsonNode order = cms.get(LIST + "/1").assertStatus(200).json();

		assertThat(order.get("recipientName").asString()).isEqualTo("Nguyễn Văn Khách");
		assertThat(order.get("items").get(0).get("sku").asString()).isEqualTo("COCA");
		assertThat(order.get("items").size()).isEqualTo(2);
		assertThat(order.get("grandTotal").asLong()).isEqualTo(50_000);
		assertThat(order.get("payment").get("method").asString()).isEqualTo("BANK_TRANSFER");
		assertThat(order.get("payment").get("dueAt").isNull()).isFalse();
		assertThat(order.get("allowedActions").toString()).isEqualTo("[\"CANCEL\",\"RECEIVE_PAYMENT\"]");
		assertThat(order.get("history").get(0).get("actor").asString()).isEqualTo("CUSTOMER");
		assertThat(order.get("version").asLong()).isZero();
	}

	@Test
	void tenThousandOrdersStayFast() {
		jdbc.update("""
				insert into orders (code, status, recipient_name, phone, address_line, ward, province, subtotal,
				                    shipping_fee, grand_total, idempotency_key, search_text, created_at, updated_at)
				select 'DH' || translate(lpad(n::text, 8, '0'), '0123456789', 'ABCDEFGHJK'),
				       (array['PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'])[1 + n % 4], 'Khách ' || n,
				       '09' || lpad(n::text, 8, '0'), 'x', 'x', 'x', 10000, 0, 10000, gen_random_uuid(),
				       'x' || E'\n09' || lpad(n::text, 8, '0') || E'\nkhach ' || n, now() - n * interval '1 minute', now()
				from generate_series(1, 10000) n
				""");
		jdbc.update("""
				insert into payment (order_id, method, status, amount, created_at, updated_at)
				select id, 'COD', case when status = 'COMPLETED' then 'SUCCEEDED' else 'PENDING' end, 10000, now(), now()
				from orders
				""");
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
		try {
			for (String query : List.of("?size=100", "?size=100&page=100", "?status=PENDING&size=100",
					"?paymentStatus=SUCCEEDED&size=100", "?q=khach%209999", "?from=2020-01-01&to=2030-01-01&size=100")) {
				long start = System.nanoTime();
				cms.get(LIST + query).assertStatus(200);
				assertThat(Duration.ofNanos(System.nanoTime() - start)).as(query).isLessThan(Duration.ofSeconds(1));
			}
			statistics.clear();
			cms.get(LIST + "?size=5");
			long small = statistics.getPrepareStatementCount();
			statistics.clear();
			cms.get(LIST + "?size=100");
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(small);
		}
		finally {
			statistics.setStatisticsEnabled(false);
		}
	}

}
