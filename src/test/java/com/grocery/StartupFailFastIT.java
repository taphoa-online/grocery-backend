package com.grocery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.ServerSocket;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Q3 / FR-016b / SC-009 — khởi động mà không kết nối được database thì dừng ngay.
 * FR-018 / FR-020 — mật khẩu đọc từ biến DB_PASSWORD và không bao giờ bị in ra log.
 * <p>
 * Cấu hình truyền qua tham số dòng lệnh (độ ưu tiên cao nhất, thắng cả file .env nếu có).
 */
@ExtendWith(OutputCaptureExtension.class)
class StartupFailFastIT {

	private static final String SECRET = "MatKhauBiMat_123";

	@Test
	void stopsWithin30SecondsWhenDatabaseIsUnreachable(CapturedOutput output) throws Exception {
		int closedPort = freePort();

		long start = System.nanoTime();
		assertThatThrownBy(() -> SpringApplication.run(GroceryBackendApplication.class, "--server.port=0",
				"--DB_URL=jdbc:postgresql://localhost:" + closedPort + "/khong_co", "--DB_PASSWORD=" + SECRET))
			.isInstanceOf(Exception.class);
		Duration took = Duration.ofNanos(System.nanoTime() - start);

		assertThat(took).isLessThan(Duration.ofSeconds(30));
		assertThat(output).contains("Connection to localhost:" + closedPort + " refused");
		assertThat(output).doesNotContain(SECRET);
	}

	@Test
	void wrongPasswordFailsFastWithoutPrintingIt(CapturedOutput output) {
		try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")) {
			postgres.start();

			assertThatThrownBy(() -> SpringApplication.run(GroceryBackendApplication.class, "--server.port=0",
					"--DB_URL=" + postgres.getJdbcUrl(), "--DB_USERNAME=" + postgres.getUsername(),
					"--DB_PASSWORD=" + SECRET))
				.isInstanceOf(Exception.class);
		}

		assertThat(output).contains("password authentication failed");
		assertThat(output).doesNotContain(SECRET);
	}

	/** FR-016 (003) — thiếu hoặc khoá ký JWT quá ngắn thì không khởi động, và không in giá trị khoá ra log. */
	@Test
	void missingOrShortJwtSecretStopsStartup(CapturedOutput output) {
		String shortSecret = "a2hvYS1uZ2FuLTE2LWJ5dGU="; // "khoa-ngan-16-byte" — chỉ 17 byte
		try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")) {
			postgres.start();
			String[] db = { "--server.port=0", "--DB_URL=" + postgres.getJdbcUrl(),
					"--DB_USERNAME=" + postgres.getUsername(), "--DB_PASSWORD=" + postgres.getPassword() };

			assertThatThrownBy(() -> SpringApplication.run(GroceryBackendApplication.class,
					concat(db, "--grocery.auth.jwt.secret=")))
				.isInstanceOf(Exception.class);
			assertThat(output).contains("JWT_SECRET", "MISSING");

			assertThatThrownBy(() -> SpringApplication.run(GroceryBackendApplication.class,
					concat(db, "--grocery.auth.jwt.secret=" + shortSecret)))
				.isInstanceOf(Exception.class);
			assertThat(output).contains("JWT_SECRET", "TOO_SHORT");
		}

		assertThat(output).doesNotContain(shortSecret);
	}

	private static String[] concat(String[] base, String extra) {
		String[] out = java.util.Arrays.copyOf(base, base.length + 1);
		out[base.length] = extra;
		return out;
	}

	private static int freePort() throws Exception {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

}
