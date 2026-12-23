package com.grocery.auth;

import com.grocery.auth.AdminAuthSession.RevokeReason;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface AdminAuthSessionRepository extends JpaRepository<AdminAuthSession, UUID> {

	/** {@code SELECT … FOR UPDATE}: hai lần gia hạn song song cùng phiên chạy lần lượt. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from AdminAuthSession s where s.id = :id")
	Optional<AdminAuthSession> findByIdForUpdate(@Param("id") UUID id);

	/** Thu hồi mọi phiên còn hiệu lực của tài khoản, trừ phiên đang dùng. Trả số phiên bị thu hồi. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update AdminAuthSession s set s.revokedAt = :now, s.revokeReason = :reason
			where s.accountId = :accountId and s.id <> :keep and s.revokedAt is null
			""")
	int revokeAllExcept(@Param("accountId") long accountId, @Param("keep") UUID keepSessionId,
			@Param("reason") RevokeReason reason, @Param("now") Instant now);

	/** Xoá phiên đã kết thúc trước mốc (thu hồi / hết hạn tuyệt đối / bỏ dở); refresh token xoá theo cascade. */
	@Modifying
	@Query(value = """
			delete from admin_auth_session
			where revoked_at < :endedBefore or expires_at < :endedBefore or last_refreshed_at < :lastRefreshedBefore
			""", nativeQuery = true)
	int deleteEnded(@Param("endedBefore") Instant endedBefore, @Param("lastRefreshedBefore") Instant lastRefreshedBefore);

}
