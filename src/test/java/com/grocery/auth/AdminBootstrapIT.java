package com.grocery.auth;

import com.grocery.auth.domain.BootstrapDecision.BootstrapConfig;
import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** US4 — tạo tài khoản quản trị đầu tiên từ biến môi trường (FR-014, FR-015). */
@SpringBootTest
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class AdminBootstrapIT {

	private static final String PASSWORD = "mat-khau-ban-dau-456";

	@Autowired
	AuthService service;

	@Autowired
	AuthProperties properties;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void clearAccounts() {
		jdbc.update("delete from admin_account");
	}

	/** Trả lại tài khoản quản trị của test cho các IT khác. */
	@AfterEach
	void restoreTestAdmin() {
		jdbc.update("delete from admin_account");
		service.bootstrapAdmin(properties.bootstrap().toConfig());
	}

	String hashOf(String email) {
		return jdbc.queryForObject("select password_hash from admin_account where email = ?", String.class, email);
	}

	long accounts() {
		return jdbc.queryForObject("select count(*) from admin_account", Long.class);
	}

	@Test
	void createsFirstAdminWithArgon2idHash(CapturedOutput output) {
		service.bootstrapAdmin(new BootstrapConfig(" Chu@TapHoa.vn ", "Chủ tiệm", PASSWORD));

		assertThat(accounts()).isEqualTo(1);
		assertThat(jdbc.queryForMap("select display_name, role, status from admin_account where email = ?",
				"chu@taphoa.vn"))
			.containsEntry("display_name", "Chủ tiệm")
			.containsEntry("role", "ADMIN")
			.containsEntry("status", "ACTIVE");
		assertThat(hashOf("chu@taphoa.vn")).startsWith("{argon2id-owasp}$argon2id$v=19$m=19456,t=2,p=1$");
		assertThat(output).contains("auth.bootstrap.created", "c***@taphoa.vn").doesNotContain(PASSWORD);
	}

	@Test
	void neverOverwritesExistingAdmin(CapturedOutput output) {
		service.bootstrapAdmin(new BootstrapConfig("chu@taphoa.vn", "Chủ tiệm", PASSWORD));
		String hash = hashOf("chu@taphoa.vn");

		service.bootstrapAdmin(new BootstrapConfig("khac@taphoa.vn", "Người khác", "mat-khau-khac-789"));

		assertThat(accounts()).isEqualTo(1);
		assertThat(hashOf("chu@taphoa.vn")).isEqualTo(hash);
		assertThat(output).contains("auth.bootstrap.password_still_set", "ADMIN_BOOTSTRAP_PASSWORD")
			.doesNotContain("mat-khau-khac-789");
	}

	@Test
	void missingConfigListsAllVariablesWithoutFailing(CapturedOutput output) {
		service.bootstrapAdmin(new BootstrapConfig(null, " ", ""));

		assertThat(accounts()).isZero();
		assertThat(output).contains("auth.bootstrap.skipped", "ADMIN_BOOTSTRAP_EMAIL", "ADMIN_BOOTSTRAP_NAME",
				"ADMIN_BOOTSTRAP_PASSWORD");
	}

	@Test
	void invalidConfigIsSkipped(CapturedOutput output) {
		service.bootstrapAdmin(new BootstrapConfig("chu@taphoa.vn", "Chủ tiệm", "ngan"));

		assertThat(accounts()).isZero();
		assertThat(output).contains("auth.bootstrap.skipped", "PASSWORD_TOO_SHORT").doesNotContain("=ngan");
	}

	@Test
	void testAdminFromConfigCanLogIn() {
		service.bootstrapAdmin(properties.bootstrap().toConfig());

		assertThat(hashOf(HttpApi.ADMIN_EMAIL)).startsWith("{argon2id-owasp}");
	}

}
