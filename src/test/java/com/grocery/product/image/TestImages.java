package com.grocery.product.image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Base64;

/** Ảnh mẫu thật, cỡ 16×12: mở được bằng trình duyệt, không kèm thông tin riêng tư. */
public final class TestImages {

	public static final byte[] JPEG = encode("jpg");

	public static final byte[] PNG = encode("png");

	/** JDK không ghi được WebP nên nhúng sẵn tệp do {@code cwebp} tạo. */
	public static final byte[] WEBP = Base64.getDecoder()
		.decode("UklGRkoAAABXRUJQVlA4ID4AAACwAQCdASoQAAwAAoBCJbACdAEOtW9oAP75/Nlt0Kgh7yU1ohQatBSfClD5kPcHw5Kr//wK"
				+ "6nv+0zwze74gAA==");

	private TestImages() {
	}

	/** JPEG dài đúng {@code size} byte: độn byte 0 vào cuối dữ liệu hình, trước điểm kết thúc ảnh. */
	public static byte[] jpegOf(int size) {
		int endMarker = JPEG.length - 2;
		byte[] out = Arrays.copyOf(Arrays.copyOf(JPEG, endMarker), size);
		System.arraycopy(JPEG, endMarker, out, size - 2, 2);
		return out;
	}

	/** Hình có màu thay đổi theo cả hai chiều để nhận ra ảnh bị xoay, lệch hay đổi màu. */
	public static BufferedImage picture() {
		BufferedImage image = new BufferedImage(16, 12, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				image.setRGB(x, y, x * 16 << 16 | y * 20 << 8 | 90);
			}
		}
		return image;
	}

	private static byte[] encode(String format) {
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			if (!ImageIO.write(picture(), format, out)) {
				throw new IllegalStateException("Không ghi được ảnh mẫu " + format);
			}
			return out.toByteArray();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
