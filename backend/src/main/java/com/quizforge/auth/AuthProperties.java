package com.quizforge.auth;

import com.quizforge.auth.dto.AuthDtos;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sessionTtl   how long a sign-in stays valid; afterwards the learner must sign in again
 * @param demoPassword when set, a {@code demo} account with this password is ready at startup (local demos and
 *                     reviews); blank disables it
 * @param login        brute-force protection for sign-in
 */
@ConfigurationProperties("quizforge.auth")
public record AuthProperties(Duration sessionTtl, String demoPassword, Login login) {

    public AuthProperties {
        if (sessionTtl == null || sessionTtl.isNegative() || sessionTtl.isZero()) {
            throw new IllegalArgumentException("quizforge.auth.session-ttl must be a positive duration");
        }
        if (demoPassword != null && !demoPassword.isBlank()) {
            int bytes = demoPassword.getBytes(StandardCharsets.UTF_8).length;
            if (demoPassword.length() < AuthDtos.MIN_PASSWORD_LENGTH || bytes > AuthDtos.MAX_PASSWORD_BYTES) {
                throw new IllegalArgumentException("quizforge.auth.demo-password must be %d-%d characters"
                        .formatted(AuthDtos.MIN_PASSWORD_LENGTH, AuthDtos.MAX_PASSWORD_BYTES));
            }
        }
        login = login == null ? Login.DEFAULTS : login;
    }

    public boolean demoAccountEnabled() {
        return demoPassword != null && !demoPassword.isBlank();
    }

    /**
     * @param maxFailures consecutive failed sign-ins for one username before it is locked out
     * @param lockout     how long the lockout lasts; failures older than this are forgotten
     */
    public record Login(int maxFailures, Duration lockout) {

        public static final Login DEFAULTS = new Login(5, Duration.ofMinutes(15));

        public Login {
            if (maxFailures < 1) {
                throw new IllegalArgumentException("quizforge.auth.login.max-failures must be at least 1");
            }
            if (lockout == null || lockout.isNegative() || lockout.isZero()) {
                throw new IllegalArgumentException("quizforge.auth.login.lockout must be a positive duration");
            }
        }
    }
}
