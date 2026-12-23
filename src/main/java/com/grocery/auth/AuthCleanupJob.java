package com.grocery.auth;

import com.grocery.auth.domain.CleanupPolicy;
import com.grocery.auth.domain.CleanupPolicy.Cutoffs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;

/**
 * Dọn phiên đã kết thúc và lượt đăng nhập sai cũ mỗi giờ (research R10). {@code DELETE} theo mốc thời gian nên
 * chạy trùng / chạy bù đều vô hại; refresh token đi theo phiên nhờ {@code ON DELETE CASCADE}.
 */
@Component
public class AuthCleanupJob {

	private static final Logger log = LoggerFactory.getLogger(AuthCleanupJob.class);

	private final AdminAuthSessionRepository sessions;

	private final LoginAttemptRepository attempts;

	private final Clock clock;

	private final Duration idleTimeout;

	private final Duration retention;

	private final TransactionTemplate tx;

	AuthCleanupJob(AdminAuthSessionRepository sessions, LoginAttemptRepository attempts, Clock clock,
			AuthProperties properties, PlatformTransactionManager transactionManager) {
		this.sessions = sessions;
		this.attempts = attempts;
		this.clock = clock;
		this.idleTimeout = properties.session().idleTimeout();
		this.retention = properties.cleanup().retention();
		this.tx = new TransactionTemplate(transactionManager);
	}

	/** Lần đầu sau 1 phút (không tranh tài nguyên lúc khởi động), sau đó cách nhau 1 giờ, không chồng lần. */
	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
	public void cleanup() {
		Cutoffs cutoffs = CleanupPolicy.cutoffs(clock.instant(), idleTimeout, retention);
		int deletedSessions = tx.execute(s -> sessions.deleteEnded(cutoffs.endedBefore(),
				cutoffs.lastRefreshedBefore()));
		int deletedAttempts = tx.execute(s -> attempts.deleteStale(cutoffs.endedBefore(), cutoffs.now()));
		log.info("auth.cleanup deletedSessions={} deletedAttempts={}", deletedSessions, deletedAttempts);
	}

	/** Tắt được bằng {@code grocery.auth.cleanup.scheduled=false} (test gọi {@link #cleanup()} trực tiếp). */
	@Configuration(proxyBeanMethods = false)
	@EnableScheduling
	@ConditionalOnBooleanProperty(name = "grocery.auth.cleanup.scheduled", matchIfMissing = true)
	static class SchedulingConfig {

	}

}
