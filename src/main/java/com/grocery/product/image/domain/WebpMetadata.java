package com.grocery.product.image.domain;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/** Lọc WebP: khung RIFF chứa các chunk (tên + độ dài + nội dung, đệm cho chẵn byte). */
final class WebpMetadata {

	/** {@code RIFF}, độ dài, {@code WEBP}. */
	private static final int FILE_HEADER = 12;

	private static final int CHUNK_HEADER = 8;

	private static final int VP8X_LENGTH = 10;

	/** Vị trí, cỡ, thời lượng của khung hình trong {@code ANMF}; sau nó lại là các chunk. */
	private static final int FRAME_HEADER = 16;

	private static final int EXIF_FLAG = 0x08;

	private static final int XMP_FLAG = 0x04;

	private static final Set<String> BITMAPS = Set.of("VP8 ", "VP8L");

	private static final Set<String> KEPT = Set.of("ALPH", "ANIM", "ICCP");

	private WebpMetadata() {
	}

	static Optional<byte[]> strip(byte[] in) {
		if (in == null || !Bytes.startsWith(in, 0, "RIFF") || !Bytes.startsWith(in, 8, "WEBP")) {
			return Optional.empty();
		}
		long declaredEnd = 8 + Bytes.u32(in, 4, false);
		// Có phần mềm tính byte đệm cuối vào độ dài nhưng quên ghi ra.
		if (declaredEnd < FILE_HEADER || declaredEnd > in.length + 1L) {
			return Optional.empty();
		}
		int end = (int) Math.min(declaredEnd, in.length);
		boolean extended = Bytes.startsWith(in, FILE_HEADER, "VP8X");
		int orientation = 0; // 0: chưa gặp EXIF
		boolean picture = false;
		byte[] features = null;
		ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
		int pos = FILE_HEADER;
		while (pos < end) {
			int length = chunkLength(in, pos, end);
			if (length < 0) {
				return Optional.empty();
			}
			String type = Bytes.ascii(in, pos, 4);
			byte[] data = Arrays.copyOfRange(in, pos + CHUNK_HEADER, pos + CHUNK_HEADER + length);
			if (type.equals("VP8X")) {
				if (pos != FILE_HEADER || length != VP8X_LENGTH) {
					return Optional.empty();
				}
				features = data;
			}
			else if (type.equals("ANMF")) {
				Optional<byte[]> frame = stripFrame(data);
				if (frame.isEmpty()) {
					return Optional.empty();
				}
				writeChunk(body, type, frame.get());
				picture = true;
			}
			else if (type.equals("EXIF") && orientation == 0) {
				orientation = ExifOrientation.read(data);
			}
			else if (BITMAPS.contains(type) || KEPT.contains(type)) {
				writeChunk(body, type, data);
				picture |= BITMAPS.contains(type);
			}
			pos = nextChunk(pos, length);
		}
		return picture ? Optional.of(assemble(extended ? features : null, orientation, body, in.length))
				: Optional.empty();
	}

	/** Trình duyệt chỉ đọc EXIF khi {@code VP8X} có cờ tương ứng, nên hướng xoay cũng chỉ giữ trong trường hợp đó. */
	private static byte[] assemble(byte[] features, int orientation, ByteArrayOutputStream body, int capacity) {
		ByteArrayOutputStream chunks = new ByteArrayOutputStream(capacity);
		byte[] exif = new byte[0];
		if (features != null) {
			if ((features[0] & EXIF_FLAG) != 0) {
				exif = ExifOrientation.write(orientation);
			}
			byte[] cleaned = features.clone();
			cleaned[0] &= ~(EXIF_FLAG | XMP_FLAG);
			if (exif.length > 0) {
				cleaned[0] |= EXIF_FLAG;
			}
			writeChunk(chunks, "VP8X", cleaned);
		}
		chunks.writeBytes(body.toByteArray());
		if (exif.length > 0) {
			writeChunk(chunks, "EXIF", exif);
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(FILE_HEADER + chunks.size());
		out.writeBytes(ascii("RIFF"));
		out.writeBytes(Bytes.int32(4 + chunks.size(), false));
		out.writeBytes(ascii("WEBP"));
		out.writeBytes(chunks.toByteArray());
		return out.toByteArray();
	}

	/** Một khung hình của ảnh động cũng chứa được chunk lạ, nên phải lọc bên trong. */
	private static Optional<byte[]> stripFrame(byte[] frame) {
		if (frame.length < FRAME_HEADER) {
			return Optional.empty();
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(frame.length);
		out.write(frame, 0, FRAME_HEADER);
		boolean picture = false;
		int pos = FRAME_HEADER;
		while (pos < frame.length) {
			int length = chunkLength(frame, pos, frame.length);
			if (length < 0) {
				return Optional.empty();
			}
			String type = Bytes.ascii(frame, pos, 4);
			if (BITMAPS.contains(type) || type.equals("ALPH")) {
				writeChunk(out, type, Arrays.copyOfRange(frame, pos + CHUNK_HEADER, pos + CHUNK_HEADER + length));
				picture |= BITMAPS.contains(type);
			}
			pos = nextChunk(pos, length);
		}
		return picture ? Optional.of(out.toByteArray()) : Optional.empty();
	}

	/** Độ dài nội dung chunk ở {@code pos}; -1 khi chunk không nằm trọn trước {@code end}. */
	private static int chunkLength(byte[] b, int pos, int end) {
		if (end - pos < CHUNK_HEADER) {
			return -1;
		}
		long length = Bytes.u32(b, pos + 4, false);
		return length <= end - pos - CHUNK_HEADER ? (int) length : -1;
	}

	private static int nextChunk(int pos, int length) {
		return pos + CHUNK_HEADER + length + (length & 1);
	}

	private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
		out.writeBytes(ascii(type));
		out.writeBytes(Bytes.int32(data.length, false));
		out.writeBytes(data);
		if ((data.length & 1) == 1) {
			out.write(0);
		}
	}

	private static byte[] ascii(String s) {
		return s.getBytes(StandardCharsets.ISO_8859_1);
	}

}
