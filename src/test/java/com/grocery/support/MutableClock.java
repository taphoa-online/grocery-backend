package com.grocery.support;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Đồng hồ giả cho integration test: chạy theo giờ thật cộng một độ lệch tiến được. Thay bean {@code Clock} của
 * ứng dụng (mọi context test dùng chung). Test nào gọi {@link #advance} phải {@link #reset} ở {@code @AfterEach}.
 */
public class MutableClock extends Clock {

	private final AtomicReference<Duration> offset = new AtomicReference<>(Duration.ZERO);

	public void advance(Duration duration) {
		offset.updateAndGet(current -> current.plus(duration));
	}

	public void reset() {
		offset.set(Duration.ZERO);
	}

	@Override
	public Instant instant() {
		// Làm tròn micro giây như đồng hồ thật của ứng dụng (ClockConfig).
		return Instant.now().plus(offset.get()).truncatedTo(ChronoUnit.MICROS);
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException("Đồng hồ ứng dụng luôn UTC");
	}

	/** Đăng ký đồng hồ giả làm bean {@code Clock} chính (được quét tự động như {@code TestErrorController}). */
	@Configuration(proxyBeanMethods = false)
	static class Config {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock();
		}

	}

}
