package com.grocery.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Khi khởi động: tạo tài khoản quản trị đầu tiên từ {@code ADMIN_BOOTSTRAP_*} nếu database chưa có. */
@Component
class AdminBootstrapRunner implements ApplicationRunner {

	private final AuthService service;

	private final AuthProperties properties;

	AdminBootstrapRunner(AuthService service, AuthProperties properties) {
		this.service = service;
		this.properties = properties;
	}

	@Override
	public void run(ApplicationArguments args) {
		service.bootstrapAdmin(properties.bootstrap().toConfig());
	}

}
