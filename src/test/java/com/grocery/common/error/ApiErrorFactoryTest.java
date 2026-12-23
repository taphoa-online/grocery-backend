package com.grocery.common.error;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** P4 — plan.md §P4 (8 case) + ErrorCode.forHttpStatus. */
class ApiErrorFactoryTest {

	private static final Instant NOW = Instant.parse("2026-12-22T08:15:30.123Z");

	enum TestBusinessCode implements ErrorCodeSpec {
		OUT_OF_STOCK;

		@Override
		public int httpStatus() {
			return 409;
		}
	}

	@Test // 1
	void buildsNotFound() {
		ApiError e = ApiErrorFactory.create(ErrorCode.NOT_FOUND, "Không tìm thấy tài nguyên", "/api/x", "t-1", NOW, List.of());

		assertThat(e.type()).isEqualTo("about:blank");
		assertThat(e.title()).isEqualTo("Not Found");
		assertThat(e.status()).isEqualTo(404);
		assertThat(e.code()).isEqualTo("NOT_FOUND");
		assertThat(e.detail()).isEqualTo("Không tìm thấy tài nguyên");
		assertThat(e.instance()).isEqualTo("/api/x");
		assertThat(e.traceId()).isEqualTo("t-1");
		assertThat(e.errors()).isEmpty();
	}

	@Test // 2
	void validationErrorsAreSorted() {
		List<FieldErrorItem> errors = List.of(new FieldErrorItem("price", "MIN", null, "m"),
				new FieldErrorItem("name", "REQUIRED", null, "m"), new FieldErrorItem("code", "TOO_LONG", null, "m"));

		ApiError e = ApiErrorFactory.create(ErrorCode.VALIDATION_FAILED, "Dữ liệu không hợp lệ", "/api/p", "t", NOW, errors);

		assertThat(e.status()).isEqualTo(400);
		assertThat(e.title()).isEqualTo("Bad Request");
		assertThat(e.errors()).extracting(FieldErrorItem::field).containsExactly("code", "name", "price");
	}

	@Test // 3
	void supportsBusinessCodesFromOtherEnums() {
		ApiError e = ApiErrorFactory.create(TestBusinessCode.OUT_OF_STOCK, "Hết hàng", "/api/orders", "t", NOW, null);

		assertThat(e.status()).isEqualTo(409);
		assertThat(e.title()).isEqualTo("Conflict");
		assertThat(e.code()).isEqualTo("OUT_OF_STOCK");
	}

	@Test // 4
	void nullFieldErrorsBecomeEmptyList() {
		assertThat(ApiErrorFactory.create(ErrorCode.INTERNAL_ERROR, "x", "/", "t", NOW, null).errors()).isNotNull().isEmpty();
	}

	@Test // 5
	void instanceDropsQueryString() {
		assertThat(ApiErrorFactory.create(ErrorCode.NOT_FOUND, "x", "/api/x?a=1&b=2", "t", NOW, null).instance())
				.isEqualTo("/api/x");
	}

	@Test // 6
	void nullOrBlankPathBecomesRoot() {
		assertThat(ApiErrorFactory.create(ErrorCode.NOT_FOUND, "x", null, "t", NOW, null).instance()).isEqualTo("/");
		assertThat(ApiErrorFactory.create(ErrorCode.NOT_FOUND, "x", "  ", "t", NOW, null).instance()).isEqualTo("/");
	}

	@Test // 7
	void blankDetailFallsBackToGenericVietnameseMessage() {
		assertThat(ApiErrorFactory.create(ErrorCode.INTERNAL_ERROR, null, "/", "t", NOW, null).detail())
				.isEqualTo(ApiErrorFactory.FALLBACK_DETAIL);
		assertThat(ApiErrorFactory.create(ErrorCode.INTERNAL_ERROR, " ", "/", "t", NOW, null).detail())
				.isEqualTo("Đã có lỗi xảy ra, vui lòng thử lại sau");
	}

	@Test // 8
	void usesGivenTimestamp() {
		assertThat(ApiErrorFactory.create(ErrorCode.NOT_FOUND, "x", "/", "t", NOW, null).timestamp()).isEqualTo(NOW);
	}

	@Test
	void unknownStatusGetsGenericTitle() {
		assertThat(ApiErrorFactory.titleFor(418)).isEqualTo("Error");
		assertThat(ApiErrorFactory.titleFor(415)).isEqualTo("Unsupported Media Type");
	}

	@ParameterizedTest
	@CsvSource({ "400,VALIDATION_FAILED", "404,NOT_FOUND", "405,METHOD_NOT_ALLOWED", "415,UNSUPPORTED_MEDIA_TYPE",
			"500,INTERNAL_ERROR", "503,INTERNAL_ERROR", "406,MALFORMED_REQUEST", "413,PAYLOAD_TOO_LARGE", "414,MALFORMED_REQUEST" })
	void errorCodeForHttpStatus(int status, ErrorCode expected) {
		assertThat(ErrorCode.forHttpStatus(status)).isEqualTo(expected);
	}

}
