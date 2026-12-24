package com.grocery.product.image.domain;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Optional;

/** Lọc JPEG theo từng khối ({@code FF} + mã khối + độ dài). */
final class JpegMetadata {

	private static final int SOI = 0xD8;

	private static final int EOI = 0xD9;

	private static final int SOS = 0xDA;

	private static final int APP0 = 0xE0;

	private static final int APP1 = 0xE1;

	private static final int APP2 = 0xE2;

	private static final int APP14 = 0xEE;

	private static final byte[] EXIF_PREFIX = { 'E', 'x', 'i', 'f', 0, 0 };

	/** Phần cố định của JFIF; sau nó là ảnh thu nhỏ. */
	private static final int JFIF_LENGTH = 14;

	private static final int ADOBE_LENGTH = 12;

	private JpegMetadata() {
	}

	static Optional<byte[]> strip(byte[] in) {
		if (in == null || !Bytes.startsWith(in, 0, "\u00FF\u00D8\u00FF")) {
			return Optional.empty();
		}
		byte[] jfif = null;
		int orientation = 0; // 0: chưa gặp EXIF
		boolean frame = false;
		boolean scan = false;
		ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
		int pos = 2;
		while (true) {
			// Giữa hai khối có thể có byte đệm FF hoặc byte lạc; trình duyệt bỏ qua, ở đây cũng bỏ.
			while (pos < in.length && Bytes.u8(in, pos) != 0xFF) {
				pos++;
			}
			while (pos < in.length && Bytes.u8(in, pos) == 0xFF) {
				pos++;
			}
			if (pos == in.length) {
				break; // thiếu điểm kết thúc: vẫn nhận nếu đã có hình
			}
			int marker = Bytes.u8(in, pos++);
			if (marker == EOI) {
				if (scan) {
					body.write(0xFF);
					body.write(EOI);
				}
				break; // mọi thứ phía sau (ảnh phụ, video của ảnh động…) bị bỏ
			}
			if (marker == SOI) {
				return Optional.empty();
			}
			if (isStandalone(marker)) {
				continue;
			}
			if (in.length - pos < 2) {
				return Optional.empty();
			}
			int length = Bytes.u16(in, pos, true);
			if (length < 2 || length > in.length - pos) {
				return Optional.empty();
			}
			byte[] payload = Arrays.copyOfRange(in, pos + 2, pos + length);
			pos += length;

			if (marker == APP0 && jfif == null && payload.length >= JFIF_LENGTH
					&& Bytes.startsWith(payload, 0, "JFIF\0")) {
				jfif = Arrays.copyOf(payload, JFIF_LENGTH);
				jfif[JFIF_LENGTH - 2] = 0; // bỏ ảnh thu nhỏ: rộng 0, cao 0
				jfif[JFIF_LENGTH - 1] = 0;
			}
			else if (marker == APP1 && orientation == 0 && !scan && Bytes.startsWith(payload, 0, "Exif\0")) {
				orientation = ExifOrientation.read(payload);
			}
			else if (marker == APP2 && Bytes.startsWith(payload, 0, "ICC_PROFILE\0")) {
				writeSegment(body, marker, payload);
			}
			else if (marker == APP14 && payload.length >= ADOBE_LENGTH && Bytes.startsWith(payload, 0, "Adobe")) {
				writeSegment(body, marker, Arrays.copyOf(payload, ADOBE_LENGTH));
			}
			else if (isPicture(marker)) {
				frame |= isFrame(marker);
				if (marker == SOS && !frame) {
					return Optional.empty();
				}
				writeSegment(body, marker, payload);
				if (marker == SOS) {
					scan = true;
					int end = endOfScan(in, pos);
					body.write(in, pos, end - pos);
					pos = end;
				}
			}
		}
		return scan ? Optional.of(assemble(jfif, orientation, body, in.length)) : Optional.empty();
	}

	/** JFIF rồi EXIF luôn đứng đầu tệp, nên lọc lại lần nữa cho kết quả y hệt. */
	private static byte[] assemble(byte[] jfif, int orientation, ByteArrayOutputStream body, int capacity) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(capacity);
		out.write(0xFF);
		out.write(SOI);
		if (jfif != null) {
			writeSegment(out, APP0, jfif);
		}
		byte[] exif = ExifOrientation.write(orientation);
		if (exif.length > 0) {
			byte[] payload = Arrays.copyOf(EXIF_PREFIX, EXIF_PREFIX.length + exif.length);
			System.arraycopy(exif, 0, payload, EXIF_PREFIX.length, exif.length);
			writeSegment(out, APP1, payload);
		}
		out.writeBytes(body.toByteArray());
		return out.toByteArray();
	}

	private static void writeSegment(ByteArrayOutputStream out, int marker, byte[] payload) {
		int length = payload.length + 2;
		out.write(0xFF);
		out.write(marker);
		out.write(length >>> 8);
		out.write(length);
		out.writeBytes(payload);
	}

	/** Vị trí khối kế tiếp. Trong dữ liệu hình, {@code FF 00} và {@code RST} không phải khối mới. */
	private static int endOfScan(byte[] in, int from) {
		int pos = from;
		while (pos < in.length) {
			if (Bytes.u8(in, pos) != 0xFF) {
				pos++;
				continue;
			}
			int next = pos + 1;
			while (next < in.length && Bytes.u8(in, next) == 0xFF) {
				next++;
			}
			if (next < in.length && Bytes.u8(in, next) != 0 && !isRestart(Bytes.u8(in, next))) {
				return pos;
			}
			pos = Math.min(next + 1, in.length);
		}
		return in.length;
	}

	private static boolean isRestart(int marker) {
		return marker >= 0xD0 && marker <= 0xD7;
	}

	/** Mã không kèm độ dài; đứng ngoài dữ liệu hình thì vô nghĩa. */
	private static boolean isStandalone(int marker) {
		return marker <= 0x01 || isRestart(marker);
	}

	/** SOF0–SOF15, trừ ba mã dùng việc khác trong cùng dải: DHT, JPG, DAC. */
	private static boolean isFrame(int marker) {
		return marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
	}

	/** Khối cần để dựng hình: khung, bảng Huffman / số học / lượng tử, lượt quét và các tham số của chúng. */
	private static boolean isPicture(int marker) {
		return marker >= 0xC0 && marker <= 0xCF && marker != 0xC8 || marker >= SOS && marker <= 0xDF;
	}

}
