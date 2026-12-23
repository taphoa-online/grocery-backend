package com.grocery.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Kho ảnh thật (Silo) chạy trong Docker cho integration test cần ảnh. Test không nạp cấu hình này sẽ thấy kho ảnh
 * "đang hỏng".
 */
@TestConfiguration(proxyBeanMethods = false)
public class ImageStoreContainerConfig {

	/** Cùng phiên bản với {@code compose.yaml}. */
	public static final DockerImageName IMAGE = DockerImageName.parse("pgsty/silo:RELEASE.2026-12-16T00-00-00Z")
		.asCompatibleSubstituteFor("minio/minio");

	@Bean
	MinIOContainer imageStoreContainer() {
		return new MinIOContainer(IMAGE);
	}

	@Bean
	DynamicPropertyRegistrar imageStoreProperties(MinIOContainer container) {
		return registry -> {
			registry.add("grocery.image-store.endpoint", container::getS3URL);
			registry.add("grocery.image-store.access-key", container::getUserName);
			registry.add("grocery.image-store.secret-key", container::getPassword);
		};
	}

}
