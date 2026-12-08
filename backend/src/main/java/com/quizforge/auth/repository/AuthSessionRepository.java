package com.quizforge.auth.repository;

import com.quizforge.auth.model.AuthSession;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    Optional<AuthSession> findByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);

    @Modifying
    @Query("delete from AuthSession s where s.tokenHash = :tokenHash")
    int deleteByTokenHash(String tokenHash);

    /** Housekeeping on sign-in, so expired rows do not pile up without a scheduled job. */
    @Modifying
    @Query("delete from AuthSession s where s.profileId = :profileId and s.expiresAt <= :now")
    int deleteExpired(long profileId, Instant now);
}
