package com.grocery;

import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US3 — định dạng lỗi thống nhất qua HTTP thật (contracts/error-response.md, SC-002 … SC-004).
 * Endpoint sinh lỗi: {@code com.grocery.support.TestErrorController} (chỉ có trong test). Từ 003 mọi đường dẫn
 * lạ cần đăng nhập, nên kiểm 404 dưới {@code /api/__test/**} (chuỗi filter test cho phép không cần đăng nhập).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerConfig.class)
class ErrorResponseIT {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final List<String> REQUIRED_FIELDS = List.of("type", "title", "status", "detail", "instance",
			"code", "traceId", "timestamp", "errors");

	private final HttpClient http = HttpClient.newHttpClient();

	@Autowired
	Environment env;

	// ---------------------------------------------------------------- 6 mã lỗi chung

	@Test
	void unknownPathIsNotFound() throws Exception {
		Result r = send("GET", "/api/__test/khong-ton-tai", null, null, null);

		r.assertProblem(404, "NOT_FOUND");
		assertThat(r.json.get("detail").asString()).isEqualTo("Không tìm thấy tài nguyên");
		assertThat(r.json.get("instance").asString()).isEqualTo("/api/__test/khong-ton-tai");
		assertThat(r.json.get("title").asString()).isEqualTo("Not Found");
		assertThat(r.json.get("type").asString()).isEqualTo("about:blank");
	}

	@Test
	void wrongMethodIsMethodNotAllowed() throws Exception {
		send("GET", "/api/__test/validate", null, null, null).assertProblem(405, "METHOD_NOT_ALLOWED");
	}

	@Test
	void unsupportedContentTypeIs415() throws Exception {
		send("POST", "/api/__test/validate", "text/plain", "xin chao", null).assertProblem(415, "UNSUPPORTED_MEDIA_TYPE");
	}

	@Test
	void brokenJsonIsMalformedRequest() throws Exception {
		Result r = send("POST", "/api/__test/validate", "application/json", "{\"name\": ", null);

		r.assertProblem(400, "MALFORMED_REQUEST");
		assertThat(r.json.get("errors").size()).isZero();
	}

	@Test
	void unexpectedErrorHidesInternals() throws Exception {
		Result r = send("GET", "/api/__test/boom", null, null, null);

		r.assertProblem(500, "INTERNAL_ERROR");
		assertThat(r.json.get("detail").asString()).isEqualTo("Đã có lỗi xảy ra, vui lòng thử lại sau");
		assertThat(r.body).doesNotContain("SELECT", "secret_table", "Exception", "com.grocery", "at ");
	}

	// ---------------------------------------------------------------- validate (SC-003)

	@ParameterizedTest
	@CsvSource({ "1", "3", "10" })
	void reportsEveryInvalidField(int expected) throws Exception {
		Result r = send("POST", "/api/__test/validate", "application/json", bodyWithErrors(expected), null);

		r.assertProblem(400, "VALIDATION_FAILED");
		assertThat(r.json.get("detail").asString()).isEqualTo("Dữ liệu không hợp lệ");
		assertThat(r.json.get("errors").size()).isEqualTo(expected);
	}

	@Test
	void fieldErrorsCarryReasonParamsAndVietnameseMessage() throws Exception {
		Result r = send("POST", "/api/__test/validate", "application/json", bodyWithErrors(10), null);

		JsonNode errors = r.json.get("errors");
		assertThat(fieldError(errors, "name").get("reason").asString()).isEqualTo("REQUIRED");
		assertThat(fieldError(errors, "name").get("message").asString()).isEqualTo("Trường này không được để trống");

		JsonNode code = fieldError(errors, "code");
		assertThat(code.get("reason").asString()).isEqualTo("TOO_LONG");
		assertThat(code.get("params").get("max").asInt()).isEqualTo(5);
		assertThat(code.get("message").asString()).isEqualTo("Không được dài quá 5 ký tự hoặc phần tử");

		assertThat(fieldError(errors, "price").get("params").get("min").asInt()).isEqualTo(1);
		assertThat(fieldError(errors, "email").get("reason").asString()).isEqualTo("INVALID_FORMAT");
		assertThat(fieldError(errors, "items[0].quantity").get("reason").asString()).isEqualTo("MIN");

		List<String> order = new ArrayList<>();
		errors.forEach(e -> order.add(e.get("field").asString()));
		assertThat(order).startsWith("code", "email", "items[0].quantity", "items[1].quantity")
			.endsWith("items[5].quantity", "name", "price");
	}

	@Test
	void rejectedValuesAreNeverEchoed() throws Exception {
		String body = "{\"name\":\"ok\",\"code\":\"BIMAT_0123456789\",\"price\":5,\"email\":\"khong-phai-email\"}";
		Result r = send("POST", "/api/__test/validate", "application/json", body, null);

		r.assertProblem(400, "VALIDATION_FAILED");
		assertThat(r.body).doesNotContain("BIMAT_0123456789", "khong-phai-email");
	}

	@Test
	void wrongParameterTypeIsInvalidType() throws Exception {
		Result r = send("GET", "/api/__test/typed?page=abc", null, null, null);

		r.assertProblem(400, "VALIDATION_FAILED");
		assertThat(fieldError(r.json.get("errors"), "page").get("reason").asString()).isEqualTo("INVALID_TYPE");
		assertThat(r.json.get("instance").asString()).isEqualTo("/api/__test/typed");
	}

	@Test
	void missingParameterIsRequired() throws Exception {
		Result r = send("GET", "/api/__test/typed", null, null, null);

		r.assertProblem(400, "VALIDATION_FAILED");
		assertThat(fieldError(r.json.get("errors"), "page").get("reason").asString()).isEqualTo("REQUIRED");
	}

	// ---------------------------------------------------------------- lỗi nghiệp vụ (FR-012)

	@Test
	void businessExceptionUsesItsOwnCode() throws Exception {
		Result r = send("GET", "/api/__test/business", null, null, null);

		r.assertProblem(409, "TEST_CONFLICT");
		assertThat(r.json.get("title").asString()).isEqualTo("Conflict");
		assertThat(r.json.get("errors")).isEmpty();
		assertThat(r.response.headers().firstValue("Retry-After")).isEmpty();
	}

	@Test
	void businessExceptionCanCarryFieldErrors() throws Exception {
		Result r = send("GET", "/api/__test/business-field", null, null, null);

		r.assertProblem(409, "TEST_CONFLICT");
		JsonNode error = fieldError(r.json.get("errors"), "quantity");
		assertThat(error.get("reason").asString()).isEqualTo("MAX");
		assertThat(error.get("params").get("max").asInt()).isEqualTo(3);
		assertThat(error.get("message").asString()).isEqualTo("Giá trị phải nhỏ hơn hoặc bằng 3");
	}

	@Test
	void businessExceptionCanCarryRetryAfter() throws Exception {
		Result r = send("GET", "/api/__test/business-retry", null, null, null);

		r.assertProblem(409, "TEST_CONFLICT");
		assertThat(r.response.headers().firstValue("Retry-After")).contains("120");
		assertThat(r.body).doesNotContain("retryAfterSeconds");
	}

	// ---------------------------------------------------------------- traceId, timestamp

	@Test
	void reusesValidIncomingRequestId() throws Exception {
		Result r = send("GET", "/api/__test/khong-ton-tai", null, null, "abc-123");

		assertThat(r.response.headers().firstValue("X-Request-Id")).contains("abc-123");
		assertThat(r.json.get("traceId").asString()).isEqualTo("abc-123");
	}

	@Test
	void generatesRequestIdWhenMissingAndHeaderMatchesBody() throws Exception {
		Result r = send("GET", "/api/__test/khong-ton-tai", null, null, null);

		String header = r.response.headers().firstValue("X-Request-Id").orElseThrow();
		assertThat(header).isNotBlank().isEqualTo(r.json.get("traceId").asString());
	}

	@Test
	void timestampIsIsoStringInUtc() throws Exception {
		JsonNode ts = send("GET", "/api/__test/khong-ton-tai", null, null, null).json.get("timestamp");

		assertThat(ts.isString()).isTrue();
		assertThat(ts.asString()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z");
	}

	// ---------------------------------------------------------------- hỗ trợ

	/** Sinh body có đúng {@code n} lỗi (1, 3 hoặc 10). */
	private static String bodyWithErrors(int n) {
		return switch (n) {
			case 1 -> "{\"name\":\"\",\"code\":\"AB\",\"price\":5,\"email\":\"a@b.vn\",\"items\":[]}";
			case 3 -> "{\"name\":\"\",\"code\":\"ABCDEFG\",\"price\":0,\"email\":\"a@b.vn\",\"items\":[]}";
			case 10 -> "{\"name\":\"\",\"code\":\"ABCDEFG\",\"price\":0,\"email\":\"x\",\"items\":["
					+ String.join(",", IntStream.range(0, 6).mapToObj(i -> "{\"quantity\":0}").toList()) + "]}";
			default -> throw new IllegalArgumentException("n = " + n);
		};
	}

	private static JsonNode fieldError(JsonNode errors, String field) {
		for (JsonNode e : errors) {
			if (field.equals(e.get("field").asString())) {
				return e;
			}
		}
		throw new AssertionError("Không có lỗi cho trường " + field + " trong " + errors);
	}

	private Result send(String method, String path, String contentType, String body, String requestId)
			throws Exception {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + env.getProperty("local.server.port") + path))
			.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		if (contentType != null) {
			b.header("Content-Type", contentType);
		}
		if (requestId != null) {
			b.header("X-Request-Id", requestId);
		}
		HttpResponse<String> response = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
		return new Result(response, response.body(), JSON.readTree(response.body()));
	}

	private record Result(HttpResponse<String> response, String body, JsonNode json) {

		void assertProblem(int status, String code) {
			assertThat(response.statusCode()).as(body).isEqualTo(status);
			assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
					ct -> assertThat(ct).startsWith("application/problem+json"));
			REQUIRED_FIELDS.forEach(f -> assertThat(json.has(f)).as("thiếu trường " + f + " trong " + body).isTrue());
			assertThat(json.get("status").asInt()).isEqualTo(status);
			assertThat(json.get("code").asString()).isEqualTo(code);
			assertThat(json.get("errors").isArray()).isTrue();
		}

	}

}
