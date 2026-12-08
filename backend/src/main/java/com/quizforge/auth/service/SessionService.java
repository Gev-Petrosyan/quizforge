package com.quizforge.auth.service;

import com.quizforge.auth.AuthProperties;
import com.quizforge.auth.model.AuthSession;
import com.quizforge.auth.repository.AuthSessionRepository;
import com.quizforge.profile.web.CurrentProfile;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Issues, checks and revokes the server-side sessions behind bearer tokens. */
@Service
public class SessionService {

    private final AuthSessionRepository sessionRepository;
    private final AuthProperties properties;
    private final Clock clock;

    public SessionService(AuthSessionRepository sessionRepository, AuthProperties properties, Clock clock) {
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.clock = clock;
    }

    /** Runs inside the sign-in or registration transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedSession issue(long profileId) {
        Instant now = clock.instant();
        sessionRepository.deleteExpired(profileId, now);
        String token = SessionTokens.newToken();
        Instant expiresAt = now.plus(properties.sessionTtl());
        sessionRepository.save(new AuthSession(profileId, SessionTokens.hash(token), now, expiresAt));
        return new IssuedSession(token, expiresAt);
    }

    /** The profile behind a token, or empty when the token is unknown, revoked or expired. */
    @Transactional(readOnly = true)
    public Optional<CurrentProfile> authenticate(String token) {
        if (!SessionTokens.isPlausible(token)) {
            return Optional.empty();
        }
        return sessionRepository.findByTokenHashAndExpiresAtAfter(SessionTokens.hash(token), clock.instant())
                .map(session -> new CurrentProfile(session.getProfileId()));
    }

    /** Signs out one device. Revoking an unknown token is a no-op, so sign-out is idempotent. */
    @Transactional
    public void revoke(String token) {
        if (SessionTokens.isPlausible(token)) {
            sessionRepository.deleteByTokenHash(SessionTokens.hash(token));
        }
    }

    /** @param token the raw bearer token; returned to the client once and never stored */
    public record IssuedSession(String token, Instant expiresAt) {
    }
}
