package com.grocery.common.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Nguồn thời gian duy nhất của ứng dụng (UTC). Service lấy giờ qua {@link Clock} thay vì
 * {@code Instant.now()} để test có thể cố định thời gian.
 */
@Configuration
public class ClockConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
