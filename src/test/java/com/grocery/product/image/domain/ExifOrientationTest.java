package com.grocery.product.image.domain;

import com.grocery.product.image.PrivateImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static com.grocery.product.image.PrivateImages.concat;
import static com.grocery.product.image.PrivateImages.latin1;
import static org.assertj.core.api.Assertions.assertThat;

class ExifOrientationTest {

	@ParameterizedTest
	@ValueSource(ints = { 1, 2, 3, 4, 5, 6, 7, 8 })
	void readsBothByteOrdersWithOrWithoutPrefix(int orientation) {
		for (boolean bigEndian : new boolean[] { true, false }) {
			byte[] exif = PrivateImages.exif(orientation, bigEndian);

			assertThat(ExifOrientation.read(exif)).isEqualTo(orientation);
			assertThat(ExifOrientation.read(concat(latin1("Exif\0\0"), exif))).isEqualTo(orientation);
			assertThat(ExifOrientation.read(concat(latin1("Exif\0\u00FF"), exif))).isEqualTo(orientation);
		}
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 9, 65535 })
	void outOfRangeIsNormal(int orientation) {
		assertThat(ExifOrientation.read(PrivateImages.exif(orientation, true))).isEqualTo(1);
		assertThat(ExifOrientation.read(PrivateImages.exif(orientation, false))).isEqualTo(1);
	}

	@Test
	void missingOrBrokenIsNormal() {
		assertThat(ExifOrientation.read(null)).isEqualTo(1);
		assertThat(ExifOrientation.read(new byte[0])).isEqualTo(1);
		assertThat(ExifOrientation.read(latin1("Exif\0"))).isEqualTo(1);
		assertThat(ExifOrientation.read(latin1("XX\0*\0\0\0\10"))).as("sai thứ tự byte").isEqualTo(1);
		assertThat(ExifOrientation.read(latin1("MM\0*\0\0\0\10\0\0\0\0\0\0"))).as("mục lục rỗng").isEqualTo(1);
		assertThat(ExifOrientation.read(latin1("MM\0*\u00FF\u00FF\u00FF\u00FF\0\0\0\0"))).as("offset vượt tệp")
			.isEqualTo(1);
		assertThat(ExifOrientation.read(latin1("MM\0*\0\0\0\0\0\0\0\0\0\0"))).as("offset trỏ vào phần đầu").isEqualTo(1);
	}

	@Test
	void truncatedIsNormal() {
		byte[] exif = ExifOrientation.write(6);

		for (int length = 0; length < exif.length; length++) {
			assertThat(ExifOrientation.read(Arrays.copyOf(exif, length))).as("cắt còn %d byte", length).isEqualTo(1);
		}
	}

	@Test
	void wrongTypeOrCountIsNormal() {
		byte[] wrongType = ExifOrientation.write(6);
		wrongType[13] = 4;
		byte[] wrongCount = ExifOrientation.write(6);
		wrongCount[17] = 2;

		assertThat(ExifOrientation.read(wrongType)).isEqualTo(1);
		assertThat(ExifOrientation.read(wrongCount)).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 2, 3, 4, 5, 6, 7, 8 })
	void writeRoundTripsWithSingleField(int orientation) {
		byte[] exif = ExifOrientation.write(orientation);

		assertThat(ExifOrientation.read(exif)).isEqualTo(orientation);
		assertThat(exif).hasSize(26);
		assertThat(exif[9]).as("số trường").isEqualTo((byte) 1);
	}

	@ParameterizedTest
	@ValueSource(ints = { -1, 0, 1, 9, 262 })
	void nothingToWrite(int orientation) {
		assertThat(ExifOrientation.write(orientation)).isEmpty();
	}

}
