package com.grocery.product.image;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.CRC32;

/**
 * Ảnh mẫu có thông tin riêng tư ở mọi chỗ tệp có thể chứa. Mỗi chỗ đều mang chuỗi {@link #SECRET}, nên chỉ cần tìm
 * chuỗi này là biết còn sót hay không.
 */
public final class PrivateImages {

	public static final String SECRET = "GPS-10.7769,106.7009";

	/** WebP có trong suốt ({@code VP8X} + {@code ALPH} + {@code VP8}), do {@code cwebp} tạo. */
	public static final byte[] WEBP_ALPHA = Base64.getDecoder()
		.decode("UklGRpgAAABXRUJQVlA4WAoAAAAQAAAADwAACwAAQUxQSDAAAAABXyAQSBDy259lhojIHBDStpMpTGEKU0ghhRRSSCGFFOK7DhH9"
				+ "z8/jctgsJoOmSAJWUDggQgAAADACAJ0BKhAADAACgEIlsAJ0ugH4AAMgLe0AAP77GQaMZufhifeuVp+6x/fld6TdPw3dz5s7P9ev"
				+ "e89Y44XhQtaAAA==");

	/** WebP động hai khung hình, do {@code webpmux} tạo. */
	public static final byte[] WEBP_ANIMATED = Base64.getDecoder()
		.decode("UklGRsAAAABXRUJQVlA4WAoAAAACAAAADwAACwAAQU5JTQYAAAD/////AABBTk1GVgAAAAAAAAAAAA8AAAsAAGQAAABWUDggPgAA"
				+ "ALABAJ0BKhAADAACgEIlsAJ0AQ61b2gA/vn82W3QqCHvJTWiFBq0FJ8KUPmQ9wfDkqv//Arqe/7TPDN7viAAQU5NRjYAAAAAAAAA"
				+ "AAAPAAALAABkAAAAVlA4TB4AAAAvD8ACALmM6H/sIqL/ASEBYYT/dzV5IEYrJgCpyi4=");

	private PrivateImages() {
	}

	// ---------------------------------------------------------------- EXIF

	/** EXIF như máy ảnh ghi: tên máy, hướng xoay, mục lục GPS và chuỗi bí mật phía sau. */
	public static byte[] exif(int orientation, boolean bigEndian) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes(latin1(bigEndian ? "MM\0*" : "II*\0"));
		out.writeBytes(int32(8, bigEndian));
		out.writeBytes(int16(3, bigEndian));
		entry(out, 0x010F, 2, SECRET.length(), 50, bigEndian);
		entry(out, 0x0112, 3, 1, bigEndian ? orientation << 16 : orientation, bigEndian);
		entry(out, 0x8825, 4, 1, 50, bigEndian);
		out.writeBytes(int32(0, bigEndian));
		out.writeBytes(latin1(SECRET));
		return out.toByteArray();
	}

	private static void entry(ByteArrayOutputStream out, int tag, int type, int count, int value, boolean bigEndian) {
		out.writeBytes(int16(tag, bigEndian));
		out.writeBytes(int16(type, bigEndian));
		out.writeBytes(int32(count, bigEndian));
		out.writeBytes(int32(value, bigEndian));
	}

	// ---------------------------------------------------------------- JPEG

	/** JPEG như điện thoại chụp: EXIF có hướng xoay, XMP, IPTC, ghi chú, ảnh thu nhỏ và video nối sau ảnh. */
	public static byte[] jpeg(int orientation) {
		byte[] base = TestImages.JPEG;
		byte[] jfifWithThumbnail = concat(latin1("JFIF\0\1\1\0\0\1\0\1\3\3"), Arrays.copyOf(latin1(SECRET), 27));
		return concat(Arrays.copyOf(base, 2), // SOI
				segment(0xE1, concat(latin1("Exif\0\0"), exif(orientation, true))), //
				segment(0xE0, jfifWithThumbnail), //
				segment(0xE0, latin1("JFXX\0" + SECRET)), //
				segment(0xE1, latin1("http://ns.adobe.com/xap/1.0/\0" + SECRET)), //
				segment(0xE2, latin1("MPF\0" + SECRET)), //
				segment(0xED, latin1("Photoshop 3.0\0" + SECRET)), //
				segment(0xFE, latin1(SECRET)), //
				iccSegments(), //
				Arrays.copyOfRange(base, 2 + 18, base.length), // bỏ JFIF gốc
				latin1("....ftypmp42" + SECRET));
	}

	/** Hồ sơ màu sRGB thật, chia làm hai phần như ảnh có hồ sơ màu lớn. */
	public static byte[] iccSegments() {
		byte[] icc = ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData();
		int half = icc.length / 2;
		return concat(segment(0xE2, concat(latin1("ICC_PROFILE\0\1\2"), Arrays.copyOf(icc, half))),
				segment(0xE2, concat(latin1("ICC_PROFILE\0\2\2"), Arrays.copyOfRange(icc, half, icc.length))));
	}

	public static byte[] segment(int marker, byte[] payload) {
		return concat(new byte[] { (byte) 0xFF, (byte) marker }, int16(payload.length + 2, true), payload);
	}

	// ---------------------------------------------------------------- PNG

	public static byte[] png(int orientation) {
		byte[] base = TestImages.PNG;
		int headerEnd = 8 + 25;
		return concat(Arrays.copyOf(base, headerEnd), //
				pngChunk("gAMA", int32(45455, true)), //
				pngChunk("tEXt", latin1("Comment\0" + SECRET)), //
				pngChunk("zTXt", latin1("Comment\0\0" + SECRET)), //
				pngChunk("iTXt", latin1("XML:com.adobe.xmp\0\0\0\0\0" + SECRET)), //
				pngChunk("tIME", new byte[] { 7, (byte) 0xEA, 12, 24, 8, 0, 0 }), //
				pngChunk("prVt", latin1(SECRET)), //
				Arrays.copyOfRange(base, headerEnd, base.length - 12), //
				pngChunk("eXIf", exif(orientation, false)), //
				Arrays.copyOfRange(base, base.length - 12, base.length), //
				latin1(SECRET));
	}

	public static byte[] pngChunk(String type, byte[] data) {
		byte[] body = concat(latin1(type), data);
		CRC32 crc = new CRC32();
		crc.update(body);
		return concat(int32(data.length, true), body, int32((int) crc.getValue(), true));
	}

	// ---------------------------------------------------------------- WebP

	/** @param base WebP có {@code VP8X} */
	public static byte[] webp(byte[] base, int orientation) {
		byte[] chunks = Arrays.copyOfRange(base, 12, base.length);
		chunks[8] |= 0x08 | 0x04;
		return concat(riff(concat(chunks, webpChunk("EXIF", exif(orientation, false)),
				webpChunk("XMP ", latin1(SECRET)), webpChunk("PRVT", latin1(SECRET + "!")))), latin1(SECRET));
	}

	public static byte[] riff(byte[] chunks) {
		return concat(latin1("RIFF"), int32(4 + chunks.length, false), latin1("WEBP"), chunks);
	}

	public static byte[] webpChunk(String type, byte[] data) {
		return concat(latin1(type), int32(data.length, false), data, new byte[data.length & 1]);
	}

	// ---------------------------------------------------------------- byte

	public static byte[] latin1(String s) {
		return s.getBytes(StandardCharsets.ISO_8859_1);
	}

	public static String latin1(byte[] b) {
		return new String(b, StandardCharsets.ISO_8859_1);
	}

	public static byte[] concat(byte[]... parts) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		for (byte[] part : parts) {
			out.writeBytes(part);
		}
		return out.toByteArray();
	}

	private static byte[] int16(int value, boolean bigEndian) {
		byte high = (byte) (value >>> 8);
		byte low = (byte) value;
		return bigEndian ? new byte[] { high, low } : new byte[] { low, high };
	}

	private static byte[] int32(int value, boolean bigEndian) {
		return bigEndian ? concat(int16(value >>> 16, true), int16(value, true))
				: concat(int16(value, false), int16(value >>> 16, false));
	}

}
