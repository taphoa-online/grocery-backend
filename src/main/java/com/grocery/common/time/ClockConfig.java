package com.grocery.common.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/**
 * Nguồn thời gian duy nhất của ứng dụng (UTC). Service lấy giờ qua {@link Clock} thay vì
 * {@code Instant.now()} để test có thể cố định thời gian.
 * <p>
 * Làm tròn xuống micro giây: PostgreSQL ({@code TIMESTAMPTZ}) chỉ lưu tới micro giây, còn đồng hồ Linux cho
 * tới nano giây → thời gian trả ngay sau khi ghi sẽ khác thời gian đọc lại từ DB.
 */
@Configuration
public class ClockConfig {

	/** Độ chính xác khớp {@code TIMESTAMPTZ} của PostgreSQL. */
	public static final Duration PRECISION = Duration.ofNanos(1_000);

	@Bean
	Clock clock() {
		return Clock.tick(Clock.systemUTC(), PRECISION);
	}

}
