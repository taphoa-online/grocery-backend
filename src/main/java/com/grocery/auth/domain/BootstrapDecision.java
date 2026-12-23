package com.grocery.auth.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * P8 — Có tạo tài khoản quản trị đầu tiên từ biến môi trường không (research R11). Đã có tài khoản thì không
 * kiểm cấu hình, chỉ báo biến mật khẩu còn sót.
 */
public final class BootstrapDecision {

	public static final String EMAIL_VAR = "ADMIN_BOOTSTRAP_EMAIL";

	public static final String NAME_VAR = "ADMIN_BOOTSTRAP_NAME";

	public static final String PASSWORD_VAR = "ADMIN_BOOTSTRAP_PASSWORD";

	/** Giới hạn cột {@code admin_account.display_name} (data-model.md §1). */
	public static final int NAME_MAX_LENGTH = 100;

	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

	public record BootstrapConfig(String email, String name, String password) {
	}

	public enum InvalidReason {
		EMAIL_INVALID, EMAIL_TOO_LONG, NAME_TOO_LONG, PASSWORD_TOO_SHORT, PASSWORD_TOO_LONG
	}

	public sealed interface Decision permits Create, SkipExists, SkipMissing, SkipInvalid {
	}

	/** Tạo tài khoản với email đã chuẩn hoá, tên đã bỏ khoảng trắng hai đầu, mật khẩu giữ nguyên. */
	public record Create(String email, String displayName, String password) implements Decision {

		@Override
		public String toString() {
			return "Create[email=" + Emails.mask(email) + ", displayName=" + displayName + "]";
		}

	}

	public record SkipExists(boolean passwordStillConfigured) implements Decision {
	}

	public record SkipMissing(List<String> missingVariables) implements Decision {

		public SkipMissing {
			missingVariables = List.copyOf(missingVariables);
		}

	}

	public record SkipInvalid(InvalidReason reason) implements Decision {
	}

	private BootstrapDecision() {
	}

	public static Decision decide(long adminCount, BootstrapConfig config) {
		BootstrapConfig cfg = config == null ? new BootstrapConfig(null, null, null) : config;
		if (adminCount > 0) {
			return new SkipExists(!isBlank(cfg.password()));
		}
		List<String> missing = new ArrayList<>();
		if (isBlank(cfg.email())) {
			missing.add(EMAIL_VAR);
		}
		if (isBlank(cfg.name())) {
			missing.add(NAME_VAR);
		}
		if (isBlank(cfg.password())) {
			missing.add(PASSWORD_VAR);
		}
		if (!missing.isEmpty()) {
			return new SkipMissing(missing);
		}
		String email = Emails.normalize(cfg.email());
		String name = cfg.name().strip();
		return invalidReason(email, name, cfg.password()).<Decision>map(SkipInvalid::new)
			.orElseGet(() -> new Create(email, name, cfg.password()));
	}

	private static Optional<InvalidReason> invalidReason(String email, String name, String password) {
		if (email.length() > Emails.MAX_LENGTH) {
			return Optional.of(InvalidReason.EMAIL_TOO_LONG);
		}
		if (!EMAIL.matcher(email).matches()) {
			return Optional.of(InvalidReason.EMAIL_INVALID);
		}
		if (name.length() > NAME_MAX_LENGTH) {
			return Optional.of(InvalidReason.NAME_TOO_LONG);
		}
		return PasswordPolicy.check(password).map(v -> switch (v) {
			case TOO_LONG -> InvalidReason.PASSWORD_TOO_LONG;
			case TOO_SHORT, REQUIRED -> InvalidReason.PASSWORD_TOO_SHORT;
		});
	}

	private static boolean isBlank(String s) {
		return s == null || s.isBlank();
	}

}
