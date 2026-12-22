package com.grocery.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL thật chạy trong Docker cho integration test.
 * Dùng bằng {@code @Import(PostgresContainerConfig.class)}; Spring tự nối datasource vào container
 * (ghi đè DB_URL / DB_USERNAME / DB_PASSWORD) nhờ {@link ServiceConnection}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerConfig {

	public static final String IMAGE = "postgres:17-alpine";

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(IMAGE);
	}

}
