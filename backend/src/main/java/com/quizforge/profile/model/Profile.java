package com.quizforge.profile.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "profiles")
public class Profile {

    /** Preferences of a new account; the learner can change them later. */
    public static final int DEFAULT_QUESTION_COUNT = 5;
    public static final boolean DEFAULT_TIMER_ENABLED = true;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Lower-case sign-in name; null only for the credential-less prototype profile seeded in V2. */
    @Column(name = "username", length = 30, unique = true)
    private String username;

    /** BCrypt hash; the plain password is never stored. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "preferred_question_count", nullable = false)
    private short preferredQuestionCount;

    @Column(name = "timer_enabled", nullable = false)
    private boolean timerEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Profile() {
    }

    public Profile(String displayName, int preferredQuestionCount, boolean timerEnabled, Instant now) {
        this.displayName = displayName;
        this.preferredQuestionCount = (short) preferredQuestionCount;
        this.timerEnabled = timerEnabled;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** A new account with default preferences. The username must already be normalized. */
    public static Profile register(String username, String passwordHash, String displayName, Instant now) {
        Profile profile = new Profile(displayName, DEFAULT_QUESTION_COUNT, DEFAULT_TIMER_ENABLED, now);
        profile.username = username;
        profile.passwordHash = passwordHash;
        return profile;
    }

    public boolean hasCredentials() {
        return username != null;
    }

    /** Gives a credential-less profile (the V2 prototype profile) a sign-in. The username must be normalized. */
    public void assignCredentials(String username, String passwordHash, Instant now) {
        if (hasCredentials()) {
            throw new IllegalStateException("Profile %d already has credentials".formatted(id));
        }
        this.username = username;
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void changePasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void updatePreferences(String displayName, int preferredQuestionCount, boolean timerEnabled, Instant now) {
        this.displayName = displayName;
        this.preferredQuestionCount = (short) preferredQuestionCount;
        this.timerEnabled = timerEnabled;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPreferredQuestionCount() {
        return preferredQuestionCount;
    }

    public boolean isTimerEnabled() {
        return timerEnabled;
    }
}
