package com.quizforge.auth.web;

import java.util.Locale;
import java.util.Optional;

/** Reads the token out of an {@code Authorization: Bearer <token>} header. */
public final class BearerTokens {

    private static final String SCHEME = "bearer ";

    private BearerTokens() {
    }

    /** Empty when the header is missing, uses another scheme or carries no token. */
    public static Optional<String> extract(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.length() <= SCHEME.length()) {
            return Optional.empty();
        }
        String scheme = authorizationHeader.substring(0, SCHEME.length()).toLowerCase(Locale.ROOT);
        if (!scheme.equals(SCHEME)) {
            return Optional.empty();
        }
        String token = authorizationHeader.substring(SCHEME.length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }
}
