package com.quizforge.auth.service;

import com.quizforge.auth.AuthProperties;
import com.quizforge.auth.AuthProperties.Login;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing: after {@code maxFailures} consecutive failed sign-ins for one username, further
 * attempts for it are refused until {@code lockout} has passed since the last counted attempt. A successful
 * sign-in clears the count. Unknown usernames are tracked the same way, so the lockout does not reveal which
 * accounts exist.
 *
 * <p><b>Why an attempt counts before its password is checked.</b> Checking the limit first and recording the
 * failure after BCrypt (about 100 ms) would let a burst of parallel requests all pass the check before any of
 * them is recorded, so the limit could be bypassed by concurrency. {@link #recordAttempt} instead checks and
 * counts in one atomic step, and {@link #recordSuccess} removes the count when the password was right. Refused
 * attempts do not extend the lockout.
 *
 * <p>State is in memory: enough for this single-instance deployment, and a restart only forgets counts. Several
 * instances would need a shared store. Keying by username means someone can lock a known account out for the
 * lockout period; that is the usual trade-off against unlimited guessing, and it ends on its own.
 */
@Component
public class LoginThrottle {

    /** Bounds memory under a flood of random usernames: past this size, expired entries are dropped. */
    static final int PRUNE_THRESHOLD = 10_000;

    private final Map<String, Attempts> attemptsByUsername = new ConcurrentHashMap<>();
    private final Login settings;
    private final Clock clock;

    public LoginThrottle(AuthProperties properties, Clock clock) {
        this.settings = properties.login();
        this.clock = clock;
    }

    /**
     * Counts a sign-in attempt as a failure until {@link #recordSuccess} clears it.
     *
     * @param username normalized
     * @throws LoginThrottledException when the username is locked out; the attempt is then not counted
     */
    public void recordAttempt(String username) {
        Instant now = clock.instant();
        // compute() is atomic per key; an exception thrown inside it leaves the entry unchanged.
        attemptsByUsername.compute(username, (key, previous) -> {
            Attempts current = previous == null || previous.expired(now, settings) ? null : previous;
            if (current != null && current.count() >= settings.maxFailures()) {
                throw new LoginThrottledException(Duration.between(now, current.last().plus(settings.lockout())));
            }
            return new Attempts(current == null ? 1 : current.count() + 1, now);
        });
        if (attemptsByUsername.size() > PRUNE_THRESHOLD) {
            attemptsByUsername.values().removeIf(attempts -> attempts.expired(now, settings));
        }
    }

    public void recordSuccess(String username) {
        attemptsByUsername.remove(username);
    }

    private record Attempts(int count, Instant last) {

        boolean expired(Instant now, Login settings) {
            return !now.isBefore(last.plus(settings.lockout()));
        }
    }
}
