package com.eduenroll.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PasswordResetRepository extends JpaRepository<PasswordResetToken, Long> {

    @Query("select t.userId from PasswordResetToken t where t.tokenHash = :hash")
    Optional<Long> findUserId(String hash);

    @Modifying
    @Query("""
            update PasswordResetToken t set t.consumed = true
            where t.tokenHash = :hash and t.consumed = false and t.expiresAt > :now
            """)
    int consume(String hash, Instant now);

    @Modifying
    @Query("update PasswordResetToken t set t.consumed = true where t.userId = :userId and t.consumed = false")
    void invalidateForUser(Long userId);
}
