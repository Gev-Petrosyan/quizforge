package com.quizforge.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.auth.AuthProperties;
import com.quizforge.auth.AuthProperties.Login;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final Duration LOCKOUT = Duration.ofMinutes(15);
    private static final String USER = "ada";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-08T10:00:00Z"));
    private final LoginThrottle throttle = new LoginThrottle(
            new AuthProperties(Duration.ofDays(7), null, new Login(3, LOCKOUT)), clock);

    @Test
    void allowsAttemptsUntilTheFailureLimit() {
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);

        assertThatThrownBy(() -> throttle.recordAttempt(USER))
                .isInstanceOf(LoginThrottledException.class)
                .hasMessageContaining("15 minute");
    }

    @Test
    void attemptsCountBeforeTheirOutcomeIsKnownSoParallelGuessesCannotSlipPastTheLimit() {
        // Three requests arrive together; none has finished its password check, so none has reported back.
        lockOut();

        assertThatThrownBy(() -> throttle.recordAttempt(USER)).isInstanceOf(LoginThrottledException.class);
    }

    @Test
    void lockoutEndsAfterTheLockoutPeriodAndRefusedAttemptsDoNotExtendIt() {
        lockOut();
        clock.advance(LOCKOUT.minusSeconds(1));
        assertThatThrownBy(() -> throttle.recordAttempt(USER)).hasMessageContaining("1 minute");

        clock.advance(Duration.ofSeconds(1));
        assertThatCode(() -> throttle.recordAttempt(USER)).doesNotThrowAnyException();
    }

    @Test
    void oldAttemptsAreForgottenSoTheCountStartsAgain() {
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);
        clock.advance(LOCKOUT);
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);

        assertThatCode(() -> throttle.recordAttempt(USER)).doesNotThrowAnyException();
    }

    @Test
    void successClearsTheCountAndOtherUsernamesAreUnaffected() {
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);
        throttle.recordSuccess(USER);
        throttle.recordAttempt(USER);
        throttle.recordAttempt(USER);
        assertThatCode(() -> throttle.recordAttempt(USER)).doesNotThrowAnyException();

        assertThatThrownBy(() -> throttle.recordAttempt(USER)).isInstanceOf(LoginThrottledException.class);
        assertThatCode(() -> throttle.recordAttempt("grace")).doesNotThrowAnyException();
    }

    private void lockOut() {
        for (int i = 0; i < 3; i++) {
            throttle.recordAttempt(USER);
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
