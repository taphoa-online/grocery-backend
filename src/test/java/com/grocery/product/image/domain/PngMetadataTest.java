package com.grocery.product.image.domain;

import com.grocery.product.image.PrivateImages;
import com.grocery.product.image.TestImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.Arrays;

import static com.grocery.product.image.PrivateImages.concat;
import static com.grocery.product.image.PrivateImages.latin1;
import static com.grocery.product.image.PrivateImages.pngChunk;
import static org.assertj.core.api.Assertions.assertThat;

class PngMetadataTest {

	private static final byte[] SIGNATURE = Arrays.copyOf(TestImages.PNG, 8);

	private static final byte[] HEADER = Arrays.copyOfRange(TestImages.PNG, 8, 8 + 25);

	private static final byte[] DATA = Arrays.copyOfRange(TestImages.PNG, 8 + 25, TestImages.PNG.length - 12);

	private static final byte[] END = pngChunk("IEND", new byte[0]);

	@Test
	void keepsPixelsAndWritesOnlyOrientation() throws IOException {
		byte[] image = PrivateImages.png(6);

		byte[] clean = PngMetadata.strip(image).orElseThrow();

		assertThat(clean).isEqualTo(concat(SIGNATURE, HEADER, pngChunk("eXIf", ExifOrientation.write(6)),
				pngChunk("gAMA", new byte[] { 0, 0, (byte) 0xB1, (byte) 0x8F }), DATA, END));
		assertThat(JpegMetadataTest.pixels(clean)).isEqualTo(JpegMetadataTest.pixels(image)).hasSize(16 * 12);
	}

	@Test
	void noExifWhenNotRotated() {
		assertThat(latin1(PngMetadata.strip(PrivateImages.png(1)).orElseThrow())).doesNotContain("eXIf");
	}

	@ParameterizedTest
	@ValueSource(strings = { "PLTE", "tRNS", "bKGD", "gAMA", "cHRM", "sRGB", "iCCP", "cICP", "mDCV", "cLLI", "sBIT",
			"pHYs", "acTL", "fcTL", "fdAT" })
	void displayChunksAreKept(String type) {
		byte[] image = concat(SIGNATURE, HEADER, pngChunk(type, latin1("abc")), DATA, END);

		assertThat(PngMetadata.strip(image)).contains(image);
	}

	@ParameterizedTest
	@ValueSource(strings = { "tEXt", "zTXt", "iTXt", "tIME", "sPLT", "prVt", "LAAA", "\0\0\0\0" })
	void otherChunksAreDropped(String type) {
		for (byte[] data : new byte[][] { latin1("abc"), new byte[0] }) {
			byte[] image = concat(SIGNATURE, HEADER, pngChunk(type, data), DATA, END);

			assertThat(PngMetadata.strip(image)).contains(TestImages.PNG);
		}
	}

	@Test
	void everythingAfterEndIsDropped() {
		assertThat(PngMetadata.strip(concat(TestImages.PNG, pngChunk("IDAT", latin1("bi mat"))))).contains(TestImages.PNG);
	}

	@Test
	void brokenStructureIsRejected() {
		byte[] negative = concat(SIGNATURE, HEADER, latin1("\u00FF\u00FF\u00FF\u00FFtEXt"), DATA, END);
		byte[] tooLong = concat(SIGNATURE, HEADER, latin1("\0\u00FF\0\0tEXt"), DATA, END);

		assertThat(PngMetadata.strip(null)).isEmpty();
		assertThat(PngMetadata.strip(negative)).as("độ dài âm").isEmpty();
		assertThat(PngMetadata.strip(tooLong)).as("vượt tệp").isEmpty();
		assertThat(PngMetadata.strip(concat(SIGNATURE, DATA, END))).as("thiếu IHDR").isEmpty();
		assertThat(PngMetadata.strip(concat(SIGNATURE, pngChunk("IHDR", latin1("ngan")), DATA, END))).as("IHDR sai cỡ")
			.isEmpty();
		assertThat(PngMetadata.strip(concat(SIGNATURE, HEADER, END))).as("không có hình").isEmpty();
		assertThat(PngMetadata.strip(concat(SIGNATURE, HEADER, DATA))).as("thiếu IEND").isEmpty();
		assertThat(PngMetadata.strip(concat(SIGNATURE, HEADER, DATA, pngChunk("IEND", latin1("bi mat")))))
			.as("IEND có nội dung")
			.isEmpty();
	}

}
