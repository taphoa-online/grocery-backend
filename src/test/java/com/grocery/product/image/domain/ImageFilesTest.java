package com.grocery.product.image.domain;

import com.grocery.product.image.domain.ImageFiles.ImageType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ImageFilesTest {

	private static final UUID ID = UUID.fromString("0b0e3a52-1c1d-4e6f-8a9b-0123456789ab");

	private static byte[] latin1(String s) {
		return s.getBytes(StandardCharsets.ISO_8859_1);
	}

	@Test
	void detectsByContent() {
		assertThat(ImageFiles.detect(latin1("\u00FF\u00D8\u00FF\u00E0..JFIF"))).contains(ImageType.JPEG);
		assertThat(ImageFiles.detect(latin1("\u0089PNG\r\n\u001A\n..."))).contains(ImageType.PNG);
		assertThat(ImageFiles.detect(latin1("RIFF\u0001\u0002\u0003\u0004WEBPVP8 "))).contains(ImageType.WEBP);
	}

	@Test
	void exactlyTheSignatureIsEnough() {
		assertThat(ImageFiles.detect(latin1("\u00FF\u00D8\u00FF"))).contains(ImageType.JPEG);
		assertThat(ImageFiles.detect(latin1("RIFF....WEBP"))).contains(ImageType.WEBP);
	}

	@ParameterizedTest
	@ValueSource(strings = { "xin chào", "GIF89a", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>", "RIFF....WAVEfmt ",
			"RIFF....WEB", "RIFF", "\u00FF\u00D8", "\u0089PNG\n", "WEBP" })
	void otherContentIsRejected(String content) {
		assertThat(ImageFiles.detect(latin1(content))).isEmpty();
	}

	@Test
	void nullAndEmptyContent() {
		assertThat(ImageFiles.detect(null)).isEmpty();
		assertThat(ImageFiles.detect(new byte[0])).isEmpty();
	}

	@ParameterizedTest
	@EnumSource(ImageType.class)
	void fileNameRoundTrips(ImageType type) {
		assertThat(ImageFiles.typeOf(ImageFiles.fileName(ID, type))).contains(type);
	}

	@Test
	void fileNameAndUrl() {
		String name = ImageFiles.fileName(ID, ImageType.JPEG);

		assertThat(name).isEqualTo("0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg").hasSizeLessThanOrEqualTo(50);
		assertThat(ImageFiles.url(name)).isEqualTo("/api/images/" + name);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "a.jpg", "../0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg",
			"0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg/..", "0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.gif",
			"0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.JPG", "0B0E3A52-1c1d-4e6f-8a9b-0123456789ab.jpg",
			"0b0e3a52-1c1d-4e6f-8a9b-0123456789ab", "0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg\n" })
	void foreignFileNamesAreRejected(String name) {
		assertThat(ImageFiles.typeOf(name)).isEmpty();
	}

}
