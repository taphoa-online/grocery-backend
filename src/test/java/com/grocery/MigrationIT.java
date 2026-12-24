package com.grocery;

import com.grocery.support.PostgresContainerConfig;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US2 — cấu trúc database quản lý bằng phiên bản (FR-004 … FR-008, SC-005).
 */
@SpringBootTest
@Import(PostgresContainerConfig.class)
class MigrationIT {

	@Autowired
	Flyway flyway;

	@Autowired
	DataSource dataSource;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	Environment env;

	@Test
	void appliesV1OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("1");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV2OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("2");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV3OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("3");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV4OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("4");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV5OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("5");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV6OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("6");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void appliesV7OnStartup() {
		List<MigrationInfo> applied = Arrays.asList(flyway.info().applied());

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("7");
			assertThat(m.getState().isApplied()).isTrue();
			assertThat(m.getState().isFailed()).isFalse();
		});
	}

	@Test
	void secondMigrateExecutesNothing() {
		assertThat(flyway.migrate().migrationsExecuted).isZero();
	}

	@Test
	void hibernateNeverManagesSchema() {
		assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");

		List<String> tables = jdbc.queryForList(
				"select table_name from information_schema.tables where table_schema = 'public'", String.class);
		// Mọi bảng trong schema public phải do Flyway tạo. Thêm bảng mới bằng migration thì cập nhật danh
		// sách này (và docs/erd.md).
		assertThat(tables).containsExactlyInAnyOrder("flyway_schema_history", "category", "admin_account",
				"admin_auth_session", "admin_refresh_token", "admin_login_attempt", "product", "inventory",
				"product_image", "cart", "cart_item", "orders", "order_item", "payment",
				"order_status_history");
	}

	// --- FR-006, US2 #3–#4: dùng schema riêng cho từng case, migration chỉ có trong test ---

	@Test
	void rejectsMigrationModifiedAfterApplied() {
		testFlyway("t_modified", "original").migrate();

		Flyway changed = testFlyway("t_modified", "modified");

		assertThatThrownBy(changed::migrate)
				.isInstanceOf(FlywayValidateException.class)
				.hasMessageContaining("checksum");
	}

	@Test
	void rejectsDuplicateVersions() {
		assertThatThrownBy(testFlyway("t_duplicate", "duplicate")::migrate)
				.isInstanceOf(FlywayException.class)
				.hasMessageContaining("more than one migration with version 1");
	}

	@Test
	void brokenMigrationLeavesNoHalfAppliedState() {
		assertThatThrownBy(testFlyway("t_broken", "broken")::migrate).isInstanceOf(FlywayException.class);

		Integer v2Success = jdbc.queryForObject(
				"select count(*) from t_broken.flyway_schema_history where version = '2' and success", Integer.class);
		assertThat(v2Success).isZero();
		assertThat(jdbc.queryForObject("select to_regclass('t_broken.t_ok') is not null", Boolean.class)).isTrue();
		assertThat(jdbc.queryForObject("select to_regclass('t_broken.t_bad') is null", Boolean.class)).isTrue();
	}

	private Flyway testFlyway(String schema, String folder) {
		return Flyway.configure()
				.dataSource(dataSource)
				.schemas(schema)
				.locations("classpath:db/test-migrations/" + folder)
				.load();
	}

}
