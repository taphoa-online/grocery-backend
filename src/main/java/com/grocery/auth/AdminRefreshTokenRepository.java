package com.grocery.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

interface AdminRefreshTokenRepository extends JpaRepository<AdminRefreshToken, Long> {

	/** Chỉ lấy id phiên để khoá phiên TRƯỚC khi đọc trạng thái thẻ (tránh đọc trạng thái cũ khi song song). */
	@Query("select t.sessionId from AdminRefreshToken t where t.tokenHash = :hash")
	Optional<UUID> findSessionIdByTokenHash(@Param("hash") String tokenHash);

	Optional<AdminRefreshToken> findByTokenHash(String tokenHash);

}
