package com.grocery.product.image.domain;

import com.grocery.product.image.PrivateImages;
import com.grocery.product.image.TestImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static com.grocery.product.image.PrivateImages.concat;
import static com.grocery.product.image.PrivateImages.latin1;
import static com.grocery.product.image.PrivateImages.riff;
import static com.grocery.product.image.PrivateImages.webpChunk;
import static org.assertj.core.api.Assertions.assertThat;

class WebpMetadataTest {

	private static final int FLAGS = 20;

	private static final byte[] BITMAP = webpChunk("VP8 ", latin1("hinh"));

	private static byte[] strip(byte[] content) {
		return WebpMetadata.strip(content).orElseThrow();
	}

	private static byte[] vp8x(int flags) {
		return webpChunk("VP8X", new byte[] { (byte) flags, 0, 0, 0, 15, 0, 0, 11, 0, 0 });
	}

	@Test
	void keepsPictureChunksAndWritesOnlyOrientation() {
		byte[] base = PrivateImages.WEBP_ALPHA;

		byte[] clean = strip(PrivateImages.webp(base, 6));

		byte[] chunks = Arrays.copyOfRange(base, 12, base.length);
		chunks[FLAGS - 12] = 0x10 | 0x08;
		assertThat(clean).isEqualTo(riff(concat(chunks, webpChunk("EXIF", ExifOrientation.write(6)))));
	}

	@Test
	void restoresOriginalWhenNotRotated() {
		assertThat(strip(PrivateImages.webp(PrivateImages.WEBP_ALPHA, 1))).isEqualTo(PrivateImages.WEBP_ALPHA);
		assertThat(strip(PrivateImages.webp(PrivateImages.WEBP_ANIMATED, 1))).isEqualTo(PrivateImages.WEBP_ANIMATED);
	}

	@Test
	void orientationWithoutFlagIsIgnoredLikeBrowsersDo() {
		byte[] exif = webpChunk("EXIF", PrivateImages.exif(6, true));

		assertThat(strip(riff(concat(vp8x(0), BITMAP, exif)))).isEqualTo(riff(concat(vp8x(0), BITMAP)));
		assertThat(strip(riff(concat(BITMAP, exif)))).as("không có VP8X").isEqualTo(riff(BITMAP));
	}

	@Test
	void unknownChunksInsideAnimationFramesAreDropped() {
		byte[] frame = new byte[16];
		byte[] dirty = webpChunk("ANMF", concat(frame, BITMAP, webpChunk("PRVT", latin1("bi mat"))));

		assertThat(strip(riff(concat(vp8x(2), dirty)))).isEqualTo(riff(concat(vp8x(2), webpChunk("ANMF", concat(frame, BITMAP)))));
	}

	@Test
	void colorProfileIsKept() {
		byte[] image = riff(concat(vp8x(0x20), webpChunk("ICCP", latin1("mau")), BITMAP));

		assertThat(strip(image)).isEqualTo(image);
	}

	@Test
	void missingPaddingAtTheEndIsAdded() {
		byte[] full = riff(webpChunk("VP8L", latin1("hinh1")));
		byte[] missing = Arrays.copyOf(full, full.length - 1);
		byte[] notCounted = missing.clone();
		notCounted[4]--;

		assertThat(strip(full)).isEqualTo(full);
		assertThat(strip(missing)).as("độ dài có tính byte đệm").isEqualTo(full);
		assertThat(strip(notCounted)).as("độ dài không tính byte đệm").isEqualTo(full);
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 3, 200, 255 })
	void wrongFileLengthIsRejected(int length) {
		byte[] image = TestImages.WEBP.clone();
		image[4] = (byte) length;

		assertThat(WebpMetadata.strip(image)).isEmpty();
	}

	@Test
	void brokenStructureIsRejected() {
		assertThat(WebpMetadata.strip(null)).isEmpty();
		assertThat(WebpMetadata.strip(riff(vp8x(0)))).as("không có hình").isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(BITMAP, latin1("VP8L\u00FF\u00FF\u00FF\u00FF"))))).as("vượt tệp").isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(BITMAP, latin1("cut"))))).as("chunk cụt").isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(BITMAP, vp8x(0))))).as("VP8X không đứng đầu").isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(webpChunk("VP8X", latin1("ngan")), BITMAP)))).isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(vp8x(2), webpChunk("ANMF", new byte[15]))))).isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(vp8x(2), webpChunk("ANMF", new byte[16]))))).isEmpty();
		assertThat(WebpMetadata.strip(riff(concat(vp8x(2), webpChunk("ANMF", new byte[20]))))).isEmpty();
	}

}
