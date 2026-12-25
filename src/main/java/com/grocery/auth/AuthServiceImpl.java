package com.grocery.auth;

import com.grocery.auth.AdminAuthSession.RevokeReason;
import com.grocery.auth.domain.AccountStatus;
import com.grocery.auth.domain.AdminMapper;
import com.grocery.auth.domain.AdminMapper.AccountView;
import com.grocery.auth.domain.AdminMapper.AdminMe;
import com.grocery.auth.domain.AdminRole;
import com.grocery.auth.domain.AuthRules;
import com.grocery.auth.domain.AuthRules.LoginOutcome;
import com.grocery.auth.domain.BootstrapDecision;
import com.grocery.auth.domain.BootstrapDecision.BootstrapConfig;
import com.grocery.auth.domain.BootstrapDecision.Create;
import com.grocery.auth.domain.BootstrapDecision.SkipExists;
import com.grocery.auth.domain.BootstrapDecision.SkipInvalid;
import com.grocery.auth.domain.BootstrapDecision.SkipMissing;
import com.grocery.auth.domain.Emails;
import com.grocery.auth.domain.LoginThrottle;
import com.grocery.auth.domain.LoginThrottle.Locked;
import com.grocery.auth.domain.LoginThrottle.ThrottlePolicy;
import com.grocery.auth.domain.LoginThrottle.ThrottleState;
import com.grocery.auth.domain.RefreshDecision;
import com.grocery.auth.domain.RefreshDecision.Decision;
import com.grocery.auth.domain.RefreshDecision.Reject;
import com.grocery.auth.domain.RefreshDecision.RefreshInput;
import com.grocery.auth.domain.RefreshDecision.RevokeForReuse;
import com.grocery.auth.domain.RefreshDecision.Retry;
import com.grocery.auth.domain.RefreshDecision.Rotate;
import com.grocery.auth.domain.SessionPolicy;
import com.grocery.auth.domain.SessionPolicy.SessionPolicyConfig;
import com.grocery.auth.dto.TokenResponse;
import com.grocery.common.error.BusinessException;
import com.grocery.common.error.ErrorHeaders;
import com.grocery.common.security.SecretTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nối dây đăng nhập quản trị. Mọi quyết định nằm ở {@code auth.domain}; lớp này chỉ đọc/ghi DB, băm mật khẩu,
 * phát thẻ và ghi log. Transaction viết tay ({@link TransactionTemplate}) để KHÔNG giữ kết nối DB trong lúc
 * băm mật khẩu (Argon2 ~50–100 ms — research R9).
 * <p>
 * Log không bao giờ chứa mật khẩu, access token hay refresh token; email luôn được che ({@link Emails#mask}).
 */
@Service
class AuthServiceImpl implements AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

	/** Khoá advisory dành riêng cho tạo tài khoản ban đầu (khác khoá danh mục 2_002_001). */
	static final long BOOTSTRAP_LOCK = 3_003_001L;

	private final AdminAccountRepository accounts;

	private final AdminAuthSessionRepository sessions;

	private final AdminRefreshTokenRepository refreshTokens;

	private final LoginAttemptRepository attempts;

	private final TokenIssuer issuer;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	private final SessionPolicyConfig sessionPolicy;

	private final ThrottlePolicy throttlePolicy;

	private final TransactionTemplate tx;

	private final TransactionTemplate readTx;

	/** Chuỗi băm giả: email không tồn tại vẫn tốn thời gian băm như email có thật (research R8). */
	private final String dummyHash;

	AuthServiceImpl(AdminAccountRepository accounts, AdminAuthSessionRepository sessions,
			AdminRefreshTokenRepository refreshTokens, LoginAttemptRepository attempts, TokenIssuer issuer, PasswordEncoder passwordEncoder,
			Clock clock, AuthProperties properties, PlatformTransactionManager transactionManager) {
		this.accounts = accounts;
		this.sessions = sessions;
		this.refreshTokens = refreshTokens;
		this.attempts = attempts;
		this.issuer = issuer;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.sessionPolicy = properties.session().toPolicy();
		this.throttlePolicy = properties.login().toPolicy();
		this.tx = new TransactionTemplate(transactionManager);
		this.readTx = new TransactionTemplate(transactionManager);
		this.readTx.setReadOnly(true);
		this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	// ---------------------------------------------------------------- đăng nhập

	/**
	 * Ba bước (research R9): (1) đọc nhanh trạng thái khoá — đang khoá thì từ chối ngay, không so mật khẩu;
	 * (2) so mật khẩu NGOÀI transaction; (3) sai → ghi lượt sai dưới khoá dòng, đúng → xoá bộ đếm cùng lúc mở
	 * phiên. Email không có tài khoản cũng bị đếm và khoá y hệt (FR-018).
	 */
	@Override
	public Tokens login(String email, String password) {
		AdminAccount account = readTx.execute(s -> {
			rejectIfLocked(email, attempts.findById(email).map(LoginAttempt::toState).orElse(null));
			return accounts.findByEmail(email).orElse(null);
		});
		boolean matches = passwordMatches(account, password);
		AccountStatus status = account == null ? null : account.getStatus();
		if (AuthRules.loginOutcome(status, matches) != LoginOutcome.SUCCESS) {
			recordFailure(email);
			log.info("auth.login.failed email={}", Emails.mask(email));
			throw new BusinessException(AuthErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		// Băm lại (nếu tham số băm đã đổi) cũng làm ngoài transaction.
		String upgradedHash = passwordEncoder.upgradeEncoding(account.getPasswordHash())
				? passwordEncoder.encode(password) : null;
		Tokens tokens = tx.execute(s -> {
			clearFailures(email);
			Instant now = clock.instant();
			AdminAccount current = accounts.findById(account.getId()).orElseThrow();
			current.recordLogin(now);
			if (upgradedHash != null) {
				current.rehashPassword(upgradedHash, now);
			}
			return startSession(current, now);
		});
		log.info("auth.login.success email={}", Emails.mask(email));
		return tokens;
	}

	// ---------------------------------------------------------------- tạm khoá khi sai nhiều lần (P4)

	private void rejectIfLocked(String email, ThrottleState state) {
		if (LoginThrottle.check(state, clock.instant()) instanceof Locked locked) {
			throw lockedError(locked.until());
		}
	}

	/** Ghi một lượt sai dưới khoá dòng; song song cũng không đếm thiếu. Vừa bị người khác khoá → báo khoá. */
	private void recordFailure(String email) {
		tx.executeWithoutResult(s -> {
			Instant now = clock.instant();
			attempts.insertIfAbsent(email, now);
			LoginAttempt attempt = attempts.findByEmailForUpdate(email).orElseThrow();
			rejectIfLocked(email, attempt.toState());
			ThrottleState next = LoginThrottle.onFailure(attempt.toState(), now, throttlePolicy);
			attempt.apply(next, now);
			if (next.lockedUntil() != null) {
				log.warn("auth.login.locked email={} until={}", Emails.mask(email), next.lockedUntil());
			}
		});
	}

	/** Gọi trong transaction: đúng mật khẩu → xoá bộ đếm (nếu ngay lúc đó đã bị khoá thì vẫn từ chối). */
	private void clearFailures(String email) {
		attempts.findByEmailForUpdate(email).ifPresent(attempt -> {
			rejectIfLocked(email, attempt.toState());
			attempts.delete(attempt);
		});
	}

	private BusinessException lockedError(Instant until) {
		long retryAfter = LoginThrottle.retryAfterSeconds(until, clock.instant());
		return new BusinessException(AuthErrorCode.AUTH_LOGIN_LOCKED,
				Map.of("retryAt", until.truncatedTo(ChronoUnit.SECONDS).toString(),
						ErrorHeaders.RETRY_AFTER_SECONDS, retryAfter));
	}

	private boolean passwordMatches(AdminAccount account, String password) {
		if (account == null) {
			passwordEncoder.matches(password, dummyHash);
			return false;
		}
		return passwordEncoder.matches(password, account.getPasswordHash());
	}

	private Tokens startSession(AdminAccount account, Instant now) {
		UUID sessionId = UUID.randomUUID();
		// saveAndFlush: phiên phải có trong DB trước khi INSERT refresh token (khoá ngoại).
		sessions.saveAndFlush(new AdminAuthSession(sessionId, account.getId(), SessionPolicy.start(now, sessionPolicy)));
		String refreshToken = issuer.newRefreshToken();
		refreshTokens.save(new AdminRefreshToken(sessionId, SecretTokens.hash(refreshToken), now));
		return tokensFor(account, sessionId, refreshToken, now);
	}

	private Tokens tokensFor(AdminAccount account, UUID sessionId, String refreshToken, Instant now) {
		String accessToken = issuer.accessToken(account.getId(), account.getRole(), sessionId, now);
		TokenResponse body = new TokenResponse(accessToken, TokenResponse.BEARER, issuer.accessTtlSeconds(),
				AdminMapper.toMe(account.toView()));
		return new Tokens(body, refreshToken);
	}

	// ---------------------------------------------------------------- gia hạn

	/** Kết quả transaction gia hạn: lỗi được ném SAU khi commit (để thu hồi do dùng lại thẻ vẫn được lưu). */
	private sealed interface RefreshOutcome permits Issued, Failed {
	}

	private record Issued(Tokens tokens) implements RefreshOutcome {
	}

	private record Failed(AuthErrorCode code) implements RefreshOutcome {
	}

	@Override
	public Tokens refresh(String rawRefreshToken) {
		if (!SecretTokens.isWellFormed(rawRefreshToken)) {
			throw new BusinessException(AuthErrorCode.AUTH_REQUIRED);
		}
		String hash = SecretTokens.hash(rawRefreshToken);
		RefreshOutcome outcome = tx.execute(s -> refreshLocked(hash));
		return switch (outcome) {
			case Issued issued -> issued.tokens();
			case Failed failed -> throw new BusinessException(failed.code());
		};
	}

	private RefreshOutcome refreshLocked(String hash) {
		Optional<UUID> sessionId = refreshTokens.findSessionIdByTokenHash(hash);
		if (sessionId.isEmpty()) {
			return outcomeOf(RefreshDecision.decide(null, clock.instant(), sessionPolicy), null, null, null);
		}
		// Khoá phiên TRƯỚC, rồi mới đọc trạng thái thẻ: lần gia hạn song song thứ hai thấy thẻ đã xoay.
		AdminAuthSession session = sessions.findByIdForUpdate(sessionId.get()).orElseThrow();
		AdminRefreshToken token = refreshTokens.findByTokenHash(hash).orElseThrow();
		AdminAccount account = accounts.findById(session.getAccountId()).orElse(null);
		Instant now = clock.instant();
		RefreshInput input = new RefreshInput(token.getRotatedAt(), session.getLastRefreshedAt(),
				session.getExpiresAt(), session.getRevokedAt(), account == null ? null : account.getStatus());
		return outcomeOf(RefreshDecision.decide(input, now, sessionPolicy), session, token, account);
	}

	private RefreshOutcome outcomeOf(Decision decision, AdminAuthSession session, AdminRefreshToken token,
			AdminAccount account) {
		Instant now = clock.instant();
		return switch (decision) {
			case Rotate r -> {
				token.rotate(now);
				// UPDATE thẻ cũ phải chạy trước INSERT thẻ mới (UNIQUE một thẻ chưa xoay mỗi phiên).
				refreshTokens.flush();
				String newRefreshToken = issuer.newRefreshToken();
				refreshTokens.save(new AdminRefreshToken(session.getId(), SecretTokens.hash(newRefreshToken), now));
				session.refreshed(now);
				log.info("auth.refresh sid={}", session.getId());
				yield new Issued(tokensFor(account, session.getId(), newRefreshToken, now));
			}
			case Retry r -> new Failed(AuthErrorCode.AUTH_REFRESH_RETRY);
			case RevokeForReuse r -> {
				session.revoke(now, RevokeReason.REUSE_DETECTED);
				log.warn("auth.refresh.reuse_detected sid={} email={} — refresh token cũ bị dùng lại, đã thu hồi phiên",
						session.getId(), Emails.mask(account.getEmail()));
				yield new Failed(AuthErrorCode.AUTH_REQUIRED);
			}
			case Reject reject -> new Failed(reject.code());
		};
	}

	// ---------------------------------------------------------------- đăng xuất

	@Override
	public void logout(String rawRefreshToken) {
		if (!SecretTokens.isWellFormed(rawRefreshToken)) {
			return;
		}
		String hash = SecretTokens.hash(rawRefreshToken);
		tx.executeWithoutResult(s -> refreshTokens.findSessionIdByTokenHash(hash)
			.flatMap(sessions::findByIdForUpdate)
			.filter(session -> session.revoke(clock.instant(), RevokeReason.LOGOUT))
			.ifPresent(session -> log.info("auth.logout sid={} email={}", session.getId(),
					accounts.findById(session.getAccountId()).map(a -> Emails.mask(a.getEmail())).orElse("***"))));
	}

	// ---------------------------------------------------------------- tài khoản của tôi

	@Override
	public AdminMe me(long accountId) {
		return readTx.execute(s -> accounts.findById(accountId)
			.filter(a -> a.getStatus() == AccountStatus.ACTIVE)
			.map(a -> AdminMapper.toMe(a.toView()))
			.orElseThrow(() -> new BusinessException(AuthErrorCode.AUTH_REQUIRED)));
	}

	@Override
	public Map<Long, String> displayNames(Collection<Long> accountIds) {
		if (accountIds.isEmpty()) {
			return Map.of();
		}
		return readTx.execute(s -> accounts.findAllById(accountIds)
			.stream()
			.map(AdminAccount::toView)
			.collect(Collectors.toMap(AccountView::id, AccountView::displayName)));
	}

	// ---------------------------------------------------------------- đổi mật khẩu

	@Override
	public void changePassword(long accountId, UUID currentSessionId, String currentPassword, String newPassword) {
		AdminAccount account = readTx.execute(s -> {
			AdminAccount a = accounts.findById(accountId)
				.filter(found -> found.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(() -> new BusinessException(AuthErrorCode.AUTH_REQUIRED));
			rejectIfLocked(a.getEmail(), attempts.findById(a.getEmail()).map(LoginAttempt::toState).orElse(null));
			return a;
		});
		String email = account.getEmail();
		boolean matches = passwordEncoder.matches(currentPassword, account.getPasswordHash());
		Optional<AuthErrorCode> error = AuthRules.checkPasswordChange(matches, currentPassword, newPassword);
		if (error.isPresent()) {
			if (error.get() == AuthErrorCode.AUTH_CURRENT_PASSWORD_INCORRECT) {
				recordFailure(email);
				log.info("auth.password.change_failed email={}", Emails.mask(email));
			}
			throw new BusinessException(error.get());
		}
		String newHash = passwordEncoder.encode(newPassword);
		int revoked = tx.execute(s -> {
			Instant now = clock.instant();
			AdminAccount current = accounts.findByIdForUpdate(accountId).orElseThrow();
			clearFailures(email);
			current.changePassword(newHash, now);
			return sessions.revokeAllExcept(accountId, currentSessionId, RevokeReason.PASSWORD_CHANGED, now);
		});
		log.info("auth.password.changed email={} revokedSessions={}", Emails.mask(email), revoked);
	}

	// ---------------------------------------------------------------- tài khoản ban đầu

	@Override
	public void bootstrapAdmin(BootstrapConfig config) {
		tx.executeWithoutResult(s -> {
			accounts.lockForWrite(BOOTSTRAP_LOCK);
			long admins = accounts.countByRole(AdminRole.ADMIN);
			switch (BootstrapDecision.decide(admins, config)) {
				case Create c -> {
					accounts.save(new AdminAccount(c.email(), c.displayName(),
							passwordEncoder.encode(c.password()), AdminRole.ADMIN, clock.instant()));
					log.info("auth.bootstrap.created email={} — hãy đăng nhập, đổi mật khẩu rồi xoá biến "
							+ "ADMIN_BOOTSTRAP_PASSWORD", Emails.mask(c.email()));
				}
				case SkipExists e -> {
					if (e.passwordStillConfigured()) {
						log.warn("auth.bootstrap.password_still_set — đã có tài khoản quản trị nhưng biến "
								+ "ADMIN_BOOTSTRAP_PASSWORD vẫn được đặt; hãy xoá biến này");
					}
				}
				case SkipMissing m -> log.warn("auth.bootstrap.skipped — chưa có tài khoản quản trị và thiếu biến "
						+ "môi trường: {}. Đặt đủ rồi khởi động lại", String.join(", ", m.missingVariables()));
				case SkipInvalid i -> log.warn("auth.bootstrap.skipped — cấu hình tài khoản ban đầu không hợp lệ: {}",
						i.reason());
			}
		});
	}

}
