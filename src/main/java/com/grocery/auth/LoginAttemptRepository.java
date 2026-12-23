package com.grocery.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

interface LoginAttemptRepository extends JpaRepository<LoginAttempt, String> {

	/** Tạo dòng bộ đếm nếu chưa có; song song cũng chỉ một dòng (research R9). */
	@Modifying
	@Query(value = """
			insert into admin_login_attempt (email, failed_count, locked_until, last_failed_at)
			values (:email, 0, null, :now) on conflict (email) do nothing
			""", nativeQuery = true)
	int insertIfAbsent(@Param("email") String email, @Param("now") Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from LoginAttempt a where a.email = :email")
	Optional<LoginAttempt> findByEmailForUpdate(@Param("email") String email);

	/** Xoá bộ đếm có lần sai cuối trước mốc và không còn khoá. */
	@Modifying
	@Query(value = """
			delete from admin_login_attempt
			where last_failed_at < :before and (locked_until is null or locked_until <= :now)
			""", nativeQuery = true)
	int deleteStale(@Param("before") Instant before, @Param("now") Instant now);

}
