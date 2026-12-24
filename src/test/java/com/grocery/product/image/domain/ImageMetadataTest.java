package com.grocery.product.image.domain;

import com.grocery.product.image.PrivateImages;
import com.grocery.product.image.TestImages;
import com.grocery.product.image.domain.ImageFiles.ImageType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static com.grocery.product.image.PrivateImages.SECRET;
import static com.grocery.product.image.PrivateImages.latin1;
import static org.assertj.core.api.Assertions.assertThat;

/** Tính chất chung của cả ba định dạng; chi tiết từng định dạng ở test riêng. */
class ImageMetadataTest {

	static Stream<Arguments> privateImages() {
		return Stream.of(Arguments.of(ImageType.JPEG, PrivateImages.jpeg(6)),
				Arguments.of(ImageType.PNG, PrivateImages.png(6)),
				Arguments.of(ImageType.WEBP, PrivateImages.webp(PrivateImages.WEBP_ALPHA, 6)),
				Arguments.of(ImageType.WEBP, PrivateImages.webp(PrivateImages.WEBP_ANIMATED, 6)));
	}

	static Stream<Arguments> cleanImages() {
		return Stream.of(Arguments.of(ImageType.JPEG, TestImages.JPEG), Arguments.of(ImageType.PNG, TestImages.PNG),
				Arguments.of(ImageType.WEBP, TestImages.WEBP),
				Arguments.of(ImageType.WEBP, PrivateImages.WEBP_ALPHA),
				Arguments.of(ImageType.WEBP, PrivateImages.WEBP_ANIMATED));
	}

	private static byte[] strip(ImageType type, byte[] content) {
		return ImageMetadata.strip(type, content).orElseThrow();
	}

	@ParameterizedTest
	@MethodSource("privateImages")
	void removesSecretsAndIsStable(ImageType type, byte[] image) {
		byte[] original = image.clone();
		assertThat(latin1(image)).contains(SECRET);

		byte[] clean = strip(type, image);

		assertThat(latin1(clean)).doesNotContain(SECRET).doesNotContain("106.7009");
		assertThat(clean).hasSizeLessThan(image.length);
		assertThat(ImageFiles.detect(clean)).contains(type);
		assertThat(strip(type, clean)).as("lọc lần hai không đổi gì").isEqualTo(clean);
		assertThat(image).as("không sửa mảng đầu vào").isEqualTo(original);
	}

	@ParameterizedTest
	@MethodSource("cleanImages")
	void cleanImageIsUnchanged(ImageType type, byte[] image) {
		assertThat(strip(type, image)).isEqualTo(image);
	}

	@ParameterizedTest
	@MethodSource({ "privateImages", "cleanImages" })
	void truncatedOrCorruptedNeverThrowsNorGrows(ImageType type, byte[] image) {
		for (int length = 0; length <= image.length; length++) {
			check(type, Arrays.copyOf(image, length));
		}
		for (int i = 0; i < image.length; i++) {
			for (int value : new int[] { 0, 1, 0x7F, 0x80, 0xD9, 0xFF, image[i] ^ 1, image[i] + 1 }) {
				byte[] corrupted = image.clone();
				corrupted[i] = (byte) value;
				check(type, corrupted);
			}
		}
	}

	/** Kết quả nếu có phải ổn định và không dài hơn đầu vào (cột {@code size_bytes} giới hạn 5MB). */
	private static void check(ImageType type, byte[] content) {
		ImageMetadata.strip(type, content).ifPresent(clean -> {
			// WebP được bù byte đệm; tệp thiếu byte đệm có độ dài lẻ nên vẫn không vượt được giới hạn chẵn.
			assertThat(clean.length).isLessThanOrEqualTo(content.length + (type == ImageType.WEBP ? content.length % 2 : 0));
			assertThat(strip(type, clean)).isEqualTo(clean);
		});
	}

	@ParameterizedTest
	@EnumSource(ImageType.class)
	void emptyOrSignatureOnlyIsInvalid(ImageType type) {
		byte[] signature = latin1(switch (type) {
			case JPEG -> "\u00FF\u00D8\u00FF";
			case PNG -> "\u0089PNG\r\n\u001A\n";
			case WEBP -> "RIFF\4\0\0\0WEBP";
		});

		assertThat(ImageFiles.detect(signature)).contains(type);
		assertThat(ImageMetadata.strip(type, signature)).isEmpty();
		assertThat(ImageMetadata.strip(type, new byte[0])).isEmpty();
		assertThat(ImageMetadata.strip(type, null)).isEmpty();
	}

	@Test
	void typeMustMatchContent() {
		assertThat(ImageMetadata.strip(ImageType.JPEG, TestImages.PNG)).isEmpty();
		assertThat(ImageMetadata.strip(ImageType.PNG, TestImages.WEBP)).isEmpty();
		assertThat(ImageMetadata.strip(ImageType.WEBP, TestImages.JPEG)).isEmpty();
		assertThat(ImageMetadata.strip(null, TestImages.JPEG)).isEmpty();
	}

}
