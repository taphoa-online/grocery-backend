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

	private static int freePort() throws Exception {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

}
