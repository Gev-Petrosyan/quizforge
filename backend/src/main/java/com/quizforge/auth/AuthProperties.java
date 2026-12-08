package com.quizforge.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sessionTtl how long a sign-in stays valid; afterwards the learner must sign in again
 */
@ConfigurationProperties("quizforge.auth")
public record AuthProperties(Duration sessionTtl) {

    public AuthProperties {
        if (sessionTtl == null || sessionTtl.isNegative() || sessionTtl.isZero()) {
            throw new IllegalArgumentException("quizforge.auth.session-ttl must be a positive duration");
        }
    }
}
