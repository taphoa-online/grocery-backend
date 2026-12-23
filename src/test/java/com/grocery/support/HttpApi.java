package com.grocery.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gọi API thật qua HTTP trong integration test (dùng chung cho các IT của tính năng).
 * <p>
 * Giống một trình duyệt chạy CMS: giữ cookie (refresh token), tự gắn {@code Authorization: Bearer} khi đã có
 * access token, tự gắn {@code X-Requested-With} khi gọi {@code /api/admin/auth/*}. Mỗi đối tượng là một "trình
 * duyệt" riêng — hai đối tượng = hai phiên.
 */
public final class HttpApi {

	public static final JsonMapper JSON = JsonMapper.builder().build();

	/** Tài khoản do bootstrap tạo trong test ({@code src/test/resources/config/application.yaml}). */
	public static final String ADMIN_EMAIL = "admin@test.local";

	public static final String ADMIN_PASSWORD = "mat-khau-test-123";

	public static final String AUTH = "/api/admin/auth";

	private static final List<String> PROBLEM_FIELDS = List.of("type", "title", "status", "detail", "instance",
			"code", "traceId", "timestamp", "errors");

	private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

	private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

	private final String baseUrl;

	private volatile String accessToken;

	private volatile boolean csrfHeader = true;

	public HttpApi(String port) {
		this.baseUrl = "http://localhost:" + port;
	}

	// ---------------------------------------------------------------- đăng nhập

	/** Đăng nhập bằng tài khoản quản trị của test và giữ access token cho các lần gọi sau. */
	public HttpApi loginAsAdmin() {
		return login(ADMIN_EMAIL, ADMIN_PASSWORD);
	}

	public HttpApi login(String email, String password) {
		Response r = post(AUTH + "/login", loginBody(email, password)).assertStatus(200);
		accessToken = r.json().get("accessToken").asString();
		return this;
	}

	public static String loginBody(String email, String password) {
		return "{\"email\":" + JSON.writeValueAsString(email) + ",\"password\":" + JSON.writeValueAsString(password)
				+ "}";
	}

	/** Gọi {@code /refresh}; thành công thì giữ access token mới. */
	public Response refresh() {
		Response r = post(AUTH + "/refresh", null);
		if (r.status() == 200) {
			accessToken = r.json().get("accessToken").asString();
		}
		return r;
	}

	public String accessToken() {
		return accessToken;
	}

	/** Dùng một access token bất kỳ (kể cả giả mạo); {@code null} = không gửi. */
	public HttpApi withToken(String token) {
		this.accessToken = token;
		return this;
	}

	/** Không gửi {@code X-Requested-With} (kiểm chống CSRF). */
	public HttpApi withoutCsrfHeader() {
		this.csrfHeader = false;
		return this;
	}

	/** Giá trị cookie đang giữ (vd. {@code admin_refresh}), rỗng nếu không có. */
	public Optional<String> cookie(String name) {
		return cookies.getCookieStore().getCookies().stream()
			.filter(c -> c.getName().equals(name))
			.map(HttpCookie::getValue)
			.findFirst();
	}

	/** Ghi đè cookie như thể trình duyệt đang giữ giá trị này (vd. thẻ cũ bị đánh cắp). */
	public HttpApi setCookie(String name, String value) {
		HttpCookie cookie = new HttpCookie(name, value);
		cookie.setPath(AUTH);
		cookie.setVersion(0);
		URI uri = URI.create(baseUrl + AUTH);
		cookies.getCookieStore().getCookies().stream()
			.filter(c -> c.getName().equals(name))
			.toList()
			.forEach(c -> cookies.getCookieStore().remove(uri, c));
		cookies.getCookieStore().add(uri, cookie);
		return this;
	}

	// ---------------------------------------------------------------- gọi API

	public Response get(String path) {
		return send("GET", path, null);
	}

	public Response post(String path, String json) {
		return send("POST", path, json);
	}

	public Response put(String path, String json) {
		return send("PUT", path, json);
	}

	public Response delete(String path) {
		return send("DELETE", path, null);
	}

	public Response send(String method, String path, String json) {
		return send(method, path, json, Map.of());
	}

	/** Gửi một tệp dạng {@code multipart/form-data} như form của trình duyệt. */
	public Response upload(String path, String partName, String fileName, String contentType, byte[] content) {
		String boundary = "----ranh-gioi-test";
		byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + partName + "\"; filename=\""
				+ fileName + "\"\r\nContent-Type: " + contentType + "\r\n\r\n")
			.getBytes(StandardCharsets.UTF_8);
		byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
		return send("POST", path, HttpRequest.BodyPublishers.ofByteArrays(List.of(head, content, tail)),
				Map.of("Content-Type", "multipart/form-data; boundary=" + boundary));
	}

	/** Tải nội dung nhị phân (ảnh). */
	public HttpResponse<byte[]> download(String path) {
		try {
			return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).header("Accept", "image/*").build(),
					HttpResponse.BodyHandlers.ofByteArray());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
		catch (java.io.IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

	public Response send(String method, String path, String json, Map<String, String> headers) {
		Map<String, String> all = new HashMap<>(headers);
		if (json != null) {
			all.putIfAbsent("Content-Type", "application/json");
		}
		return send(method, path,
				json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json), all);
	}

	private Response send(String method, String path, HttpRequest.BodyPublisher body, Map<String, String> headers) {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
			.method(method, body);
		if (accessToken != null) {
			b.header("Authorization", "Bearer " + accessToken);
		}
		if (csrfHeader && path.startsWith(AUTH + "/")) {
			b.header("X-Requested-With", "XMLHttpRequest");
		}
		headers.forEach(b::header);
		try {
			HttpResponse<String> response = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
			String text = response.body();
			JsonNode node = text == null || text.isBlank() ? null : JSON.readTree(text);
			return new Response(response, text, node);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
		catch (java.io.IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** Kết quả một lần gọi. {@code json} là {@code null} khi body rỗng (vd. 204). */
	public record Response(HttpResponse<String> raw, String body, JsonNode json) {

		public int status() {
			return raw.statusCode();
		}

		public Response assertStatus(int expected) {
			assertThat(status()).as(body).isEqualTo(expected);
			return this;
		}

		/** Lỗi đúng định dạng chung của 001 (contracts/error-response.md) với mã cho trước. */
		public Response assertProblem(int expectedStatus, String code) {
			assertStatus(expectedStatus);
			assertThat(raw.headers().firstValue("Content-Type"))
				.hasValueSatisfying(ct -> assertThat(ct).startsWith("application/problem+json"));
			PROBLEM_FIELDS.forEach(f -> assertThat(json.has(f)).as("thiếu trường " + f + " trong " + body).isTrue());
			assertThat(json.get("code").asString()).isEqualTo(code);
			return this;
		}

		/** Tên các trường bị lỗi validate. */
		public List<String> errorFields() {
			List<String> fields = new ArrayList<>();
			json.get("errors").forEach(e -> fields.add(e.get("field").asString()));
			return fields;
		}

		/** Header {@code Set-Cookie} của cookie {@code name}, nếu có. */
		public Optional<String> setCookie(String name) {
			return raw.headers().allValues("Set-Cookie").stream().filter(v -> v.startsWith(name + "=")).findFirst();
		}

	}

}
