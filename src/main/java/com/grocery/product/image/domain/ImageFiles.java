package com.grocery.product.image.domain;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Nhận loại ảnh theo nội dung, đặt và đọc tên tệp lưu trong kho. */
public final class ImageFiles {

	/** Đường dẫn công khai để xem ảnh. */
	public static final String URL_PREFIX = "/api/images/";

	private static final Pattern FILE_NAME = Pattern
		.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

	private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };

	private static final byte[] RIFF = { 'R', 'I', 'F', 'F' };

	private static final byte[] WEBP = { 'W', 'E', 'B', 'P' };

	private ImageFiles() {
	}

	public enum ImageType {

		JPEG("jpg", "image/jpeg"), PNG("png", "image/png"), WEBP("webp", "image/webp");

		private final String extension;

		private final String contentType;

		ImageType(String extension, String contentType) {
			this.extension = extension;
			this.contentType = contentType;
		}

		public String contentType() {
			return contentType;
		}

	}

	/** Loại ảnh theo các byte đầu tệp; rỗng nếu không phải JPEG / PNG / WebP. */
	public static Optional<ImageType> detect(byte[] content) {
		if (startsWith(content, 0, JPEG)) {
			return Optional.of(ImageType.JPEG);
		}
		if (startsWith(content, 0, PNG)) {
			return Optional.of(ImageType.PNG);
		}
		// RIFF là khung chung của WAV, AVI…; 4 byte giữa là độ dài tệp.
		if (startsWith(content, 0, RIFF) && startsWith(content, 8, WEBP)) {
			return Optional.of(ImageType.WEBP);
		}
		return Optional.empty();
	}

	public static String fileName(UUID id, ImageType type) {
		return id + "." + type.extension;
	}

	/** Loại ảnh của một tên tệp do {@link #fileName} sinh ra; rỗng với mọi tên khác (kể cả {@code ../}). */
	public static Optional<ImageType> typeOf(String fileName) {
		if (fileName == null) {
			return Optional.empty();
		}
		Matcher m = FILE_NAME.matcher(fileName);
		return m.matches() ? Arrays.stream(ImageType.values()).filter(t -> t.extension.equals(m.group(1))).findFirst()
				: Optional.empty();
	}

	public static String url(String fileName) {
		return URL_PREFIX + fileName;
	}

	private static boolean startsWith(byte[] content, int offset, byte[] prefix) {
		return content != null && content.length >= offset + prefix.length
				&& Arrays.equals(content, offset, offset + prefix.length, prefix, 0, prefix.length);
	}

}
