package com.quizforge.auth.dto;

import com.quizforge.profile.dto.ProfileDtos.ProfileResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AuthDtos {

    public static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt only uses the first 72 bytes; longer passwords are rejected rather than silently truncated. */
    public static final int MAX_PASSWORD_BYTES = 72;
    public static final String USERNAME_PATTERN = "^[A-Za-z0-9._-]{3,30}$";

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotNull @Pattern(regexp = USERNAME_PATTERN,
                    message = "must be 3-30 characters: letters, digits, dot, underscore or hyphen")
            String username,
            @NotNull @Size(min = MIN_PASSWORD_LENGTH, max = MAX_PASSWORD_BYTES) String password,
            @NotBlank @Size(max = 80) String displayName) {
    }

    /** Loosely validated on purpose: a malformed sign-in is simply wrong credentials. */
    public record LoginRequest(
            @NotBlank @Size(max = 100) String username,
            @NotBlank @Size(max = 200) String password) {
    }

    /**
     * @param token     send as {@code Authorization: Bearer <token>} on every later request
     * @param expiresAt when the token stops working
     */
    public record AuthResponse(String token, Instant expiresAt, ProfileResponse profile) {
    }
}
