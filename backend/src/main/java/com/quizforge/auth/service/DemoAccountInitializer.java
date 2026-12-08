package com.quizforge.auth.service;

import com.quizforge.adaptation.service.AdaptationSettingsService;
import com.quizforge.auth.AuthProperties;
import com.quizforge.profile.dto.ProfileDtos.ProfileCredentials;
import com.quizforge.profile.dto.ProfileDtos.ProfileResponse;
import com.quizforge.profile.service.ProfileService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes a {@code demo} account available at startup when {@code quizforge.auth.demo-password} is set, so a
 * reviewer can sign in without registering. The password always matches the configuration, which keeps the
 * documented credentials true even if someone changed them in the app.
 *
 * <p>If the V2 "Demo learner" profile still has no credentials, the account takes it over rather than creating a
 * new profile, so databases from before accounts existed keep that profile's quizzes and history reachable.
 */
@Component
public class DemoAccountInitializer implements ApplicationRunner {

    public static final String DEMO_USERNAME = "demo";
    /** Seeded by V2__seed_reference_data.sql before accounts existed. */
    static final long SEEDED_PROFILE_ID = 1L;
    private static final String DEMO_DISPLAY_NAME = "Demo learner";

    private static final Logger log = LoggerFactory.getLogger(DemoAccountInitializer.class);

    private final AuthProperties properties;
    private final ProfileService profileService;
    private final AdaptationSettingsService adaptationSettingsService;
    private final PasswordEncoder passwordEncoder;

    public DemoAccountInitializer(AuthProperties properties, ProfileService profileService,
            AdaptationSettingsService adaptationSettingsService, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.profileService = profileService;
        this.adaptationSettingsService = adaptationSettingsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.demoAccountEnabled()) {
            return;
        }
        String passwordHash = passwordEncoder.encode(properties.demoPassword());
        Optional<ProfileCredentials> existing = profileService.findCredentials(DEMO_USERNAME);
        if (existing.isPresent()) {
            profileService.changePasswordHash(existing.get().profileId(), passwordHash);
        } else if (!profileService.claimProfileWithoutCredentials(SEEDED_PROFILE_ID, DEMO_USERNAME, passwordHash)) {
            ProfileResponse created = profileService.createAccount(DEMO_USERNAME, passwordHash, DEMO_DISPLAY_NAME);
            adaptationSettingsService.initializeFor(created.id());
        }
        // The password itself is never logged.
        log.info("Demo account '{}' is ready (password from QUIZFORGE_DEMO_PASSWORD)", DEMO_USERNAME);
    }
}
