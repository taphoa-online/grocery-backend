package com.grocery.product.image.domain;

import com.grocery.product.image.PrivateImages;
import com.grocery.product.image.TestImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import static com.grocery.product.image.PrivateImages.concat;
import static com.grocery.product.image.PrivateImages.latin1;
import static com.grocery.product.image.PrivateImages.segment;
import static org.assertj.core.api.Assertions.assertThat;

class JpegMetadataTest {

	private static final byte[] SOI = latin1("\u00FF\u00D8");

	private static final byte[] EOI = latin1("\u00FF\u00D9");

	private static final byte[] FRAME = segment(0xC0, new byte[] { 8, 0, 1, 0, 1, 1, 1, 0x11, 0 });

	private static final byte[] SCAN = segment(0xDA, new byte[] { 1, 1, 0, 0, 63, 0 });

	private static byte[] strip(byte[] content) {
		return JpegMetadata.strip(content).orElseThrow();
	}

	/** Chèn khối ngay sau điểm bắt đầu ảnh mẫu. */
	private static byte[] withSegments(byte[] segments) {
		return concat(SOI, segments, Arrays.copyOfRange(TestImages.JPEG, 2, TestImages.JPEG.length));
	}

	static int[] pixels(byte[] image) throws IOException {
		BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(image));
		return decoded.getRGB(0, 0, decoded.getWidth(), decoded.getHeight(), null, 0, decoded.getWidth());
	}

	@Test
	void keepsPixelsAndColorProfile() throws IOException {
		byte[] image = PrivateImages.jpeg(6);

		byte[] clean = strip(image);

		assertThat(pixels(clean)).isEqualTo(pixels(image)).hasSize(16 * 12);
		assertThat(latin1(clean)).contains(latin1(PrivateImages.iccSegments()));
	}

	@Test
	void keepsOnlyOrientationOfExif() {
		byte[] expected = segment(0xE1, concat(latin1("Exif\0\0"), ExifOrientation.write(6)));

		assertThat(latin1(strip(PrivateImages.jpeg(6)))).contains(latin1(expected));
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 1, 9 })
	void noExifWhenNotRotated(int orientation) {
		assertThat(latin1(strip(PrivateImages.jpeg(orientation)))).doesNotContain("Exif");
	}

	@Test
	void brokenExifIsDroppedButImageIsKept() {
		assertThat(strip(withSegments(segment(0xE1, latin1("Exif\0\0MM\0*hong"))))).isEqualTo(TestImages.JPEG);
	}

	@Test
	void jfifThumbnailIsDropped() {
		assertThat(latin1(strip(PrivateImages.jpeg(1)))).startsWith("\u00FF\u00D8\u00FF\u00E0\0\20JFIF\0\1\1\0\0\1\0\1\0\0");
	}

	@Test
	void adobeSegmentIsKeptWithoutExtraData() {
		byte[] adobe = latin1("Adobe\0d\0\0\0\0\1");

		byte[] clean = strip(withSegments(segment(0xEE, concat(adobe, latin1("bi mat")))));

		assertThat(latin1(clean)).contains(latin1(segment(0xEE, adobe))).doesNotContain("bi mat");
		assertThat(latin1(strip(withSegments(segment(0xEE, latin1("Khac")))))).doesNotContain("Khac");
	}

	@Test
	void progressiveImageKeepsEveryScan() throws IOException {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
			writer.setOutput(stream);
			writer.write(null, new IIOImage(TestImages.picture(), null, null), param);
		}
		finally {
			writer.dispose();
		}
		byte[] image = out.toByteArray();
		assertThat(latin1(image).split("\u00FF\u00DA", -1)).as("nhiều lượt quét").hasSizeGreaterThan(3);

		assertThat(strip(image)).isEqualTo(image);
	}

	@Test
	void metadataBetweenScansIsDropped() {
		byte[] image = concat(SOI, FRAME, SCAN, latin1("a"), segment(0xFE, latin1("bi mat")), SCAN, latin1("b"), EOI);

		assertThat(strip(image)).isEqualTo(concat(SOI, FRAME, SCAN, latin1("a"), SCAN, latin1("b"), EOI));
	}

	@Test
	void stuffedBytesAndRestartMarkersBelongToTheScan() {
		byte[] data = latin1("a\u00FF\0b\u00FF\u00D0c\u00FF\u00D7d\u00FF\u00FF\0e");
		byte[] image = concat(SOI, FRAME, SCAN, data, EOI);

		assertThat(strip(concat(image, latin1("video nối sau")))).isEqualTo(image);
	}

	@Test
	void fillAndStrayBytesBetweenSegmentsAreDropped() {
		byte[] image = concat(SOI, latin1("\u00FF\u00FF"), FRAME, latin1("lac"), SCAN, latin1("a"), EOI);

		assertThat(strip(image)).isEqualTo(concat(SOI, FRAME, SCAN, latin1("a"), EOI));
	}

	@Test
	void missingEndMarkerIsAccepted() {
		byte[] image = concat(SOI, FRAME, SCAN, latin1("abc"));

		assertThat(strip(image)).isEqualTo(image);
		assertThat(strip(concat(image, latin1("\u00FF")))).startsWith(image);
	}

	@Test
	void brokenStructureIsRejected() {
		assertThat(JpegMetadata.strip(null)).isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, latin1("\u00FF\u00E1\0\1"), FRAME, SCAN, EOI))).as("độ dài < 2").isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, FRAME, latin1("\u00FF\u00E1\u00FF\u00FFabc")))).as("vượt tệp").isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, FRAME, latin1("\u00FF\u00E1\0")))).as("cụt độ dài").isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, FRAME, EOI))).as("không có hình").isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, SCAN, latin1("a"), EOI))).as("không có khung").isEmpty();
		assertThat(JpegMetadata.strip(concat(SOI, FRAME, SOI, SCAN, EOI))).as("lồng ảnh").isEmpty();
	}

}
