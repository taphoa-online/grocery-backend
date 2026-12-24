package com.grocery.product.image.domain;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.zip.CRC32;

/** Lọc PNG theo từng chunk (độ dài + tên + nội dung + CRC). */
final class PngMetadata {

	private static final String SIGNATURE = "\u0089PNG\r\n\u001A\n";

	/** Độ dài, tên và CRC: 4 byte mỗi phần. */
	private static final int OVERHEAD = 12;

	private static final int IHDR_LENGTH = 13;

	private static final Set<String> KEPT = Set.of("PLTE", "IDAT", // hình
			"tRNS", "bKGD", // trong suốt, nền
			"gAMA", "cHRM", "sRGB", "iCCP", "cICP", "mDCV", "cLLI", "sBIT", // màu
			"pHYs", // mật độ điểm
			"acTL", "fcTL", "fdAT"); // ảnh động

	private PngMetadata() {
	}

	static Optional<byte[]> strip(byte[] in) {
		if (in == null || !Bytes.startsWith(in, 0, SIGNATURE)) {
			return Optional.empty();
		}
		int headerEnd = SIGNATURE.length() + OVERHEAD + IHDR_LENGTH;
		int orientation = 0; // 0: chưa gặp EXIF
		boolean picture = false;
		ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
		int pos = SIGNATURE.length();
		while (in.length - pos >= OVERHEAD) {
			long length = Bytes.u32(in, pos, true);
			if (length > in.length - pos - OVERHEAD) {
				return Optional.empty();
			}
			String type = Bytes.ascii(in, pos + 4, 4);
			int data = pos + 8;
			int next = data + (int) length + 4;
			if (pos == SIGNATURE.length()) {
				if (!type.equals("IHDR") || length != IHDR_LENGTH) {
					return Optional.empty();
				}
			}
			else if (type.equals("IEND")) {
				if (!picture || length != 0) {
					return Optional.empty();
				}
				body.write(in, pos, OVERHEAD);
				return Optional.of(assemble(in, headerEnd, orientation, body)); // bỏ mọi thứ sau IEND
			}
			else if (type.equals("eXIf") && orientation == 0) {
				orientation = ExifOrientation.read(Arrays.copyOfRange(in, data, data + (int) length));
			}
			else if (KEPT.contains(type)) {
				picture |= type.equals("IDAT");
				body.write(in, pos, next - pos);
			}
			pos = next;
		}
		return Optional.empty();
	}

	/** EXIF mới luôn đứng ngay sau {@code IHDR}, nên lọc lại lần nữa cho kết quả y hệt. */
	private static byte[] assemble(byte[] in, int headerEnd, int orientation, ByteArrayOutputStream body) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
		out.write(in, 0, headerEnd);
		byte[] exif = ExifOrientation.write(orientation);
		if (exif.length > 0) {
			writeChunk(out, "eXIf", exif);
		}
		out.writeBytes(body.toByteArray());
		return out.toByteArray();
	}

	private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
		byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
		CRC32 crc = new CRC32();
		crc.update(name);
		crc.update(data);
		out.writeBytes(Bytes.int32(data.length, true));
		out.writeBytes(name);
		out.writeBytes(data);
		out.writeBytes(Bytes.int32((int) crc.getValue(), true));
	}

}
