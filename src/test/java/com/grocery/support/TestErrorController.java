package com.grocery.support;

import com.grocery.common.error.BusinessException;
import com.grocery.common.error.ErrorHeaders;
import com.grocery.common.error.ErrorCodeSpec;
import com.grocery.common.error.FieldErrorItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Endpoint CHỈ có trong test, dùng để sinh đủ loại lỗi cho {@code ErrorResponseIT}.
 * Không nằm trong src/main nên không bao giờ có trên môi trường thật.
 */
@RestController
@RequestMapping("/api/__test")
public class TestErrorController {

	public enum TestErrorCode implements ErrorCodeSpec {
		TEST_CONFLICT;

		@Override
		public int httpStatus() {
			return 409;
		}
	}

	public record Item(@Positive Integer quantity) {
	}

	public record CreateRequest(
			@NotBlank String name,
			@Size(max = 5) String code,
			@Min(1) Integer price,
			@Email String email,
			@Valid List<Item> items) {
	}

	@PostMapping("/validate")
	public CreateRequest validate(@Valid @RequestBody CreateRequest request) {
		return request;
	}

	@GetMapping("/typed")
	public int typed(@RequestParam int page) {
		return page;
	}

	@GetMapping("/boom")
	public String boom() {
		throw new IllegalStateException("SELECT * FROM secret_table WHERE password = 'x'");
	}

	@GetMapping("/business")
	public String business() {
		throw new BusinessException(TestErrorCode.TEST_CONFLICT, Map.of("ten", "Mì gói"));
	}

	@GetMapping("/business-field")
	public String businessField() {
		throw new BusinessException(TestErrorCode.TEST_CONFLICT, Map.of(),
				List.of(new FieldErrorItem("quantity", "MAX", Map.of("max", 3), null)));
	}

	@GetMapping("/business-retry")
	public String businessRetry() {
		throw new BusinessException(TestErrorCode.TEST_CONFLICT,
				Map.of(ErrorHeaders.RETRY_AFTER_SECONDS, 120L));
	}

}
