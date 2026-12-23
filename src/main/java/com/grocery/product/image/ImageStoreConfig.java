package com.grocery.product.image;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.Duration;

/** Client S3 cho kho không phải AWS (research R2). Đổi sang AWS S3 / R2 chỉ cần đổi cấu hình. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ImageStoreProperties.class)
class ImageStoreConfig {

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);

	private static final Duration ATTEMPT_TIMEOUT = Duration.ofSeconds(5);

	/** Gồm cả các lần SDK tự thử lại. */
	private static final Duration TOTAL_TIMEOUT = Duration.ofSeconds(15);

	@Bean(destroyMethod = "close")
	S3Client imageStoreClient(ImageStoreProperties properties) {
		return S3Client.builder()
			.endpointOverride(properties.endpoint())
			.region(Region.of(properties.region()))
			.forcePathStyle(true)
			.credentialsProvider(StaticCredentialsProvider
				.create(AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
			.requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
			.responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
			.httpClientBuilder(UrlConnectionHttpClient.builder()
				.connectionTimeout(CONNECT_TIMEOUT)
				.socketTimeout(ATTEMPT_TIMEOUT))
			.overrideConfiguration(o -> o.apiCallAttemptTimeout(ATTEMPT_TIMEOUT).apiCallTimeout(TOTAL_TIMEOUT))
			.build();
	}

}
