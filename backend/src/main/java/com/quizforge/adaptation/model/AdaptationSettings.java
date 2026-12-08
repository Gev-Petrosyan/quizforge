package com.quizforge.adaptation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * Per-profile adaptation state that is not tied to a topic: the live parameters and the reset epoch.
 * Its row is locked by every operation that changes adaptation state for the profile, which serializes
 * attempt completion, settings changes and resets without deadlocks (always settings first).
 */
@Entity
@Table(name = "adaptation_settings")
public class AdaptationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, unique = true, updatable = false)
    private long profileId;

    @Embedded
    private AdaptationParameters parameters;

    @Column(nullable = false)
    private int epoch;

    @Column(name = "last_reset_at")
    private Instant lastResetAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected AdaptationSettings() {
    }

    public AdaptationSettings(long profileId, Instant now) {
        this.profileId = profileId;
        this.parameters = AdaptationParameters.DEFAULTS;
        this.epoch = 1;
        this.updatedAt = now;
    }

    public void changeParameters(AdaptationParameters newParameters, Instant now) {
        this.parameters = newParameters;
        this.updatedAt = now;
    }

    /** Restores the initial parameters and starts a new epoch; history from earlier epochs is kept. */
    public void reset(Instant now) {
        this.parameters = AdaptationParameters.DEFAULTS;
        this.epoch++;
        this.lastResetAt = now;
        this.updatedAt = now;
    }

    public long getProfileId() {
        return profileId;
    }

    public AdaptationParameters getParameters() {
        return parameters;
    }

    public int getEpoch() {
        return epoch;
    }

    public Instant getLastResetAt() {
        return lastResetAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
