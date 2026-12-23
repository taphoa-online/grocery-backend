package com.grocery.product.image;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * Cấu hình kho ảnh {@code grocery.image-store.*}. {@code toString} không bao giờ in khoá.
 *
 * @param region bắt buộc theo chuẩn S3; kho tự dựng bỏ qua giá trị này
 */
@ConfigurationProperties("grocery.image-store")
public record ImageStoreProperties(URI endpoint, String region, String accessKey, String secretKey, String bucket) {

	@Override
	public String toString() {
		return "ImageStoreProperties[endpoint=" + endpoint + ", region=" + region + ", bucket=" + bucket
				+ ", accessKey=***, secretKey=***]";
	}

}
