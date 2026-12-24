package com.grocery.product.image.domain;

import com.grocery.product.image.domain.ImageFiles.ImageType;

import java.util.Optional;

/**
 * Bỏ thông tin riêng tư (vị trí, thời gian chụp, tên máy, ảnh thu nhỏ cũ…) khỏi tệp ảnh.
 * <p>
 * Chỉ chép lại những khối nằm trong danh sách cho phép, không giải nén nên hình giữ nguyên từng điểm ảnh. Hướng xoay
 * được giữ bằng một EXIF mới chỉ có đúng trường đó, nếu không ảnh chụp dọc sẽ bị nằm ngang.
 */
public final class ImageMetadata {

	private ImageMetadata() {
	}

	/**
	 * Kết quả không dài hơn {@code content}, trừ WebP thiếu byte đệm cuối tệp được bù đúng 1 byte.
	 * @return rỗng khi tệp hỏng hoặc không đúng {@code type}
	 */
	public static Optional<byte[]> strip(ImageType type, byte[] content) {
		if (type == null || content == null) {
			return Optional.empty();
		}
		return switch (type) {
			case JPEG -> JpegMetadata.strip(content);
			case PNG -> PngMetadata.strip(content);
			case WEBP -> WebpMetadata.strip(content);
		};
	}

}
