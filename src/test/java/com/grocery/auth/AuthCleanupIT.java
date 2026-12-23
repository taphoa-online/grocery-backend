package com.grocery.auth;

import com.grocery.support.HttpApi;
import com.grocery.support.PostgresContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** R10 — job dọn phiên đã kết thúc và lượt đăng nhập sai quá 7 ngày. Seed thẳng bằng SQL. */
@SpringBootTest
@Import(PostgresContainerConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthCleanupIT {

	@Autowired
	AuthCleanupJob job;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder encoder;

	@Autowired
	Clock clock;

	Instant now;

	long adminId;

	@BeforeEach
	void setUp() {
		new AuthTestData(jdbc, encoder).reset();
		now = clock.instant();
		adminId = jdbc.queryForObject("select id from admin_account where email = ?", Long.class, HttpApi.ADMIN_EMAIL);
	}

	UUID session(Instant created, Instant lastRefreshed, Instant revoked) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into admin_auth_session (id, account_id, created_at, last_refreshed_at, expires_at, revoked_at,
				                                revoke_reason)
				values (?, ?, ?, ?, ?, ?, ?)
				""", id, adminId, ts(created), ts(lastRefreshed), ts(created.plus(Duration.ofHours(12))), ts(revoked),
				revoked == null ? null : "LOGOUT");
		jdbc.update("""
				insert into admin_refresh_token (session_id, token_hash, created_at, rotated_at)
				values (?, ?, ?, null)
				""", id, "%064d".formatted(Math.abs(id.getMostSignificantBits())), ts(lastRefreshed));
		return id;
	}

	void attempt(String email, Instant lastFailed, Instant lockedUntil) {
		jdbc.update("insert into admin_login_attempt (email, failed_count, locked_until, last_failed_at) values (?, ?, ?, ?)",
				email, lockedUntil == null ? 3 : 0, ts(lockedUntil), ts(lastFailed));
	}

	static Timestamp ts(Instant i) {
		return i == null ? null : Timestamp.from(i);
	}

	List<UUID> sessionIds() {
		return jdbc.queryForList("select id from admin_auth_session", UUID.class);
	}

	List<String> attemptEmails() {
		return jdbc.queryForList("select email from admin_login_attempt", String.class);
	}

	long tokens() {
		return jdbc.queryForObject("select count(*) from admin_refresh_token", Long.class);
	}

	@Test
	void deletesSessionsEndedMoreThanSevenDaysAgo(CapturedOutput output) {
		Instant eightDays = now.minus(Duration.ofDays(8));
		Instant sixDays = now.minus(Duration.ofDays(6));
		UUID idleOld = session(eightDays, eightDays, null);
		UUID revokedOld = session(now.minus(Duration.ofDays(7).plusHours(1)), now.minus(Duration.ofDays(7).plusHours(1)),
				now.minus(Duration.ofDays(7).plusMinutes(1)));
		UUID idleRecent = session(sixDays, sixDays, null);
		UUID alive = session(now.minus(Duration.ofMinutes(10)), now.minus(Duration.ofMinutes(1)), null);

		job.cleanup();

		assertThat(sessionIds()).containsExactlyInAnyOrder(idleRecent, alive).doesNotContain(idleOld, revokedOld);
		assertThat(tokens()).as("refresh token đi theo phiên (cascade)").isEqualTo(2);
		assertThat(output).contains("auth.cleanup deletedSessions=2 deletedAttempts=0");
	}

	@Test
	void deletesOldUnlockedAttemptsOnly() {
		attempt("cu@test.local", now.minus(Duration.ofDays(8)), null);
		attempt("moi@test.local", now.minus(Duration.ofDays(6)), null);
		attempt("dang-khoa@test.local", now.minus(Duration.ofDays(8)), now.plus(Duration.ofMinutes(5)));
		attempt("het-khoa-cu@test.local", now.minus(Duration.ofDays(8)), now.minus(Duration.ofDays(8)));

		job.cleanup();

		assertThat(attemptEmails()).containsExactlyInAnyOrder("moi@test.local", "dang-khoa@test.local");
	}

	@Test
	void runningTwiceIsHarmless() {
		session(now.minus(Duration.ofDays(8)), now.minus(Duration.ofDays(8)), null);
		attempt("cu@test.local", now.minus(Duration.ofDays(8)), null);

		job.cleanup();
		job.cleanup();

		assertThat(sessionIds()).isEmpty();
		assertThat(attemptEmails()).isEmpty();
	}

}
