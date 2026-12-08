package com.quizforge.profile.service;

import com.quizforge.profile.dto.ProfileDtos.ProfileCredentials;
import com.quizforge.profile.dto.ProfileDtos.ProfileResponse;
import com.quizforge.profile.dto.ProfileDtos.UpdateProfileRequest;
import com.quizforge.profile.model.Profile;
import com.quizforge.profile.repository.ProfileRepository;
import com.quizforge.shared.error.ConflictException;
import com.quizforge.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final Clock clock;

    public ProfileService(ProfileRepository profileRepository, Clock clock) {
        this.profileRepository = profileRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(long profileId) {
        return toResponse(load(profileId));
    }

    @Transactional
    public ProfileResponse updateProfile(long profileId, UpdateProfileRequest request) {
        Profile profile = load(profileId);
        profile.updatePreferences(request.displayName().trim(), request.preferredQuestionCount(),
                request.timerEnabled(), clock.instant());
        return toResponse(profile);
    }

    /**
     * Creates an account inside the caller's registration transaction, so the profile, its adaptation
     * settings and its first session are committed together.
     *
     * @param username     already normalized to lower case
     * @param passwordHash BCrypt hash of the password
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ProfileResponse createAccount(String username, String passwordHash, String displayName) {
        if (profileRepository.existsByUsername(username)) {
            throw usernameTaken();
        }
        try {
            Profile profile = profileRepository.saveAndFlush(
                    Profile.register(username, passwordHash, displayName, clock.instant()));
            return toResponse(profile);
        } catch (DataIntegrityViolationException ex) {
            // Two registrations raced for the same name; the unique constraint decided.
            throw usernameTaken();
        }
    }

    /** Empty when no account has this (normalized) username. */
    @Transactional(readOnly = true)
    public Optional<ProfileCredentials> findCredentials(String username) {
        return profileRepository.findByUsername(username)
                .map(profile -> new ProfileCredentials(profile.getId(), profile.getPasswordHash()));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void changePasswordHash(long profileId, String passwordHash) {
        load(profileId).changePasswordHash(passwordHash, clock.instant());
    }

    /**
     * Gives an existing profile without credentials a sign-in, keeping all its data.
     *
     * @return false when the profile does not exist or already has credentials
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean claimProfileWithoutCredentials(long profileId, String username, String passwordHash) {
        return profileRepository.findById(profileId)
                .filter(profile -> !profile.hasCredentials())
                .map(profile -> {
                    profile.assignCredentials(username, passwordHash, clock.instant());
                    return true;
                })
                .orElse(false);
    }

    private Profile load(long profileId) {
        return profileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("profile", profileId));
    }

    public static ConflictException usernameTaken() {
        return new ConflictException("USERNAME_TAKEN", "This username is already taken.");
    }

    private static ProfileResponse toResponse(Profile profile) {
        return new ProfileResponse(profile.getId(), profile.getUsername(), profile.getDisplayName(),
                profile.getPreferredQuestionCount(), profile.isTimerEnabled());
    }
}
