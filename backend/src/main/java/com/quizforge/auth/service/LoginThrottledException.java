package com.quizforge.auth.service;

import com.quizforge.shared.error.ApiException;
import java.time.Duration;
import org.springframework.http.HttpStatus;

/** Too many consecutive failed sign-ins for one username; see {@link LoginThrottle}. */
public class LoginThrottledException extends ApiException {

    public LoginThrottledException(Duration remaining) {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_SIGN_IN_ATTEMPTS",
                "Too many failed sign-in attempts. Try again in %s.".formatted(minutes(remaining)));
    }

    /** Rounded up, so the learner never retries a little too early. */
    private static String minutes(Duration duration) {
        long minutes = Math.max(1, (duration.toSeconds() + 59) / 60);
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }
}
