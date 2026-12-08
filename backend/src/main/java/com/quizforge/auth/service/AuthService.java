package com.quizforge.auth.service;

import com.quizforge.adaptation.service.AdaptationSettingsService;
import com.quizforge.auth.dto.AuthDtos;
import com.quizforge.auth.dto.AuthDtos.AuthResponse;
import com.quizforge.auth.dto.AuthDtos.LoginRequest;
import com.quizforge.auth.dto.AuthDtos.RegisterRequest;
import com.quizforge.auth.service.SessionService.IssuedSession;
import com.quizforge.profile.dto.ProfileDtos.ProfileCredentials;
import com.quizforge.profile.dto.ProfileDtos.ProfileResponse;
import com.quizforge.profile.service.ProfileService;
import com.quizforge.shared.error.BusinessRuleViolationException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration and sign-in. Passwords are hashed with BCrypt; each sign-in issues a new session token. */
@Service
public class AuthService {

    private final ProfileService profileService;
    private final AdaptationSettingsService adaptationSettingsService;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;
    /** Checked against when the username is unknown, so both failure paths take the same time. */
    private final String timingDummyHash;

    public AuthService(ProfileService profileService, AdaptationSettingsService adaptationSettingsService,
            SessionService sessionService, PasswordEncoder passwordEncoder) {
        this.profileService = profileService;
        this.adaptationSettingsService = adaptationSettingsService;
        this.sessionService = sessionService;
        this.passwordEncoder = passwordEncoder;
        this.timingDummyHash = passwordEncoder.encode("timing-equalization-only");
    }

    /** Creates the profile, its default adaptation settings and a first session in one transaction. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (exceedsBcryptLimit(request.password())) {
            throw new BusinessRuleViolationException("INVALID_PASSWORD", "The password is not valid.",
                    List.of("password: must be at most %d bytes when encoded as UTF-8"
                            .formatted(AuthDtos.MAX_PASSWORD_BYTES)));
        }
        ProfileResponse profile = profileService.createAccount(normalize(request.username()),
                passwordEncoder.encode(request.password()), request.displayName().trim());
        adaptationSettingsService.initializeFor(profile.id());
        return respond(sessionService.issue(profile.id()), profile);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        Optional<ProfileCredentials> credentials = profileService.findCredentials(normalize(request.username()));
        boolean tooLong = exceedsBcryptLimit(request.password());
        String hash = credentials.map(ProfileCredentials::passwordHash).orElse(timingDummyHash);
        boolean matches = !tooLong && passwordEncoder.matches(request.password(), hash);
        if (credentials.isEmpty() || !matches) {
            throw new InvalidCredentialsException();
        }
        long profileId = credentials.get().profileId();
        return respond(sessionService.issue(profileId), profileService.getProfile(profileId));
    }

    public void logout(String token) {
        sessionService.revoke(token);
    }

    static String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > AuthDtos.MAX_PASSWORD_BYTES;
    }

    private static AuthResponse respond(IssuedSession session, ProfileResponse profile) {
        return new AuthResponse(session.token(), session.expiresAt(), profile);
    }
}
