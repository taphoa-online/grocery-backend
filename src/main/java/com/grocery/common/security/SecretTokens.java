package com.grocery.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Mã bí mật mờ (refresh token, mã giỏ hàng): mã hoá byte ngẫu nhiên thành chuỗi, băm để lưu DB, kiểm định dạng
 * trước khi truy vấn. Byte ngẫu nhiên do nơi gọi sinh (hàm pure không tự sinh ngẫu nhiên).
 */
public final class SecretTokens {

	public static final int BYTES = 32;

	/** 32 byte → base64url không padding = 43 ký tự. */
	public static final int LENGTH = 43;

	private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{" + LENGTH + "}");

	private SecretTokens() {
	}

	public static String encode(byte[] randomBytes) {
		if (randomBytes == null || randomBytes.length != BYTES) {
			throw new IllegalArgumentException("Cần đúng " + BYTES + " byte ngẫu nhiên");
		}
		return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
	}

	/** SHA-256 hex chữ thường (64 ký tự) — giá trị các cột {@code token_hash}. */
	public static String hash(String token) {
		if (token == null) {
			throw new IllegalArgumentException("token null");
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("JDK thiếu SHA-256", ex);
		}
	}

	public static boolean isWellFormed(String token) {
		return token != null && FORMAT.matcher(token).matches();
	}

}
