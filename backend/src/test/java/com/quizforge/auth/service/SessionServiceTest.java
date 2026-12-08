package com.quizforge.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizforge.auth.AuthProperties;
import com.quizforge.auth.model.AuthSession;
import com.quizforge.auth.repository.AuthSessionRepository;
import com.quizforge.auth.service.SessionService.IssuedSession;
import com.quizforge.profile.web.CurrentProfile;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final Duration TTL = Duration.ofDays(7);

    private final AuthSessionRepository repository = mock(AuthSessionRepository.class);
    private final SessionService service = new SessionService(repository, new AuthProperties(TTL, null, null),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void issuedTokenIsRandomAndOnlyItsHashIsStored() {
        IssuedSession first = service.issue(7);
        IssuedSession second = service.issue(7);

        assertThat(first.token()).hasSize(43).isNotEqualTo(second.token());
        assertThat(first.expiresAt()).isEqualTo(NOW.plus(TTL));
        ArgumentCaptor<AuthSession> saved = ArgumentCaptor.forClass(AuthSession.class);
        verify(repository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().getFirst().getProfileId()).isEqualTo(7);
        verify(repository, times(2)).deleteExpired(7, NOW);
    }

    @Test
    void authenticateLooksUpUnexpiredSessionsByHash() {
        String token = "a".repeat(43);
        when(repository.findByTokenHashAndExpiresAtAfter(eq(SessionTokens.hash(token)), eq(NOW)))
                .thenReturn(Optional.of(new AuthSession(7, SessionTokens.hash(token), NOW, NOW.plus(TTL))));

        assertThat(service.authenticate(token)).contains(new CurrentProfile(7));
    }

    @Test
    void expiredOrUnknownTokensAreRejected() {
        when(repository.findByTokenHashAndExpiresAtAfter(any(), any())).thenReturn(Optional.empty());

        assertThat(service.authenticate("b".repeat(43))).isEmpty();
        assertThat(service.authenticate("x".repeat(SessionTokens.MAX_TOKEN_LENGTH + 1))).isEmpty();
        assertThat(service.authenticate(" ")).isEmpty();
    }

    @Test
    void hashIsStableHexSha256() {
        assertThat(SessionTokens.hash("token")).hasSize(64).matches("[0-9a-f]+")
                .isEqualTo(SessionTokens.hash("token"));
    }
}
