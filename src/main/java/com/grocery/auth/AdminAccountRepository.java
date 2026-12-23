package com.grocery.auth;

import com.grocery.auth.domain.AdminRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

	Optional<AdminAccount> findByEmail(String email);

	long countByRole(AdminRole role);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from AdminAccount a where a.id = :id")
	Optional<AdminAccount> findByIdForUpdate(@Param("id") long id);

	/** Khoá advisory trong transaction hiện tại (tự nhả khi commit/rollback). */
	@Query(value = "select 1 from (select pg_advisory_xact_lock(:key)) as l", nativeQuery = true)
	Integer lockForWrite(@Param("key") long key);

}
