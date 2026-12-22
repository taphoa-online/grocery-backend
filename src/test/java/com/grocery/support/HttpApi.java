package com.grocery.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Gọi API thật qua HTTP trong integration test (dùng chung cho các IT của tính năng). */
public final class HttpApi {

	public static final JsonMapper JSON = JsonMapper.builder().build();

	private static final List<String> PROBLEM_FIELDS = List.of("type", "title", "status", "detail", "instance",
			"code", "traceId", "timestamp", "errors");

	private final HttpClient http = HttpClient.newHttpClient();

	private final String baseUrl;

	public HttpApi(String port) {
		this.baseUrl = "http://localhost:" + port;
	}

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
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
			.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
		if (json != null) {
			b.header("Content-Type", "application/json");
		}
		try {
			HttpResponse<String> response = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
			String body = response.body();
			JsonNode node = body == null || body.isBlank() ? null : JSON.readTree(body);
			return new Response(response, body, node);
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

	}

}
