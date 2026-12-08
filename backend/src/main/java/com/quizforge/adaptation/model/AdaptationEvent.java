package com.quizforge.adaptation.model;

import com.quizforge.adaptation.engine.AdaptationAlgorithm.AttemptEvaluation;
import com.quizforge.shared.domain.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** Append-only audit record explaining one change to adaptation state. Never updated or deleted. */
@Entity
@Table(name = "adaptation_events")
public class AdaptationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Column(nullable = false, updatable = false)
    private int epoch;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 20)
    private AdaptationEventType type;

    @Column(name = "topic_id", updatable = false)
    private Long topicId;

    @Column(name = "attempt_id", updatable = false)
    private Long attemptId;

    @Column(name = "previous_mastery", updatable = false, precision = 7, scale = 6)
    private BigDecimal previousMastery;

    @Column(name = "new_mastery", updatable = false, precision = 7, scale = 6)
    private BigDecimal newMastery;

    @Column(updatable = false, precision = 7, scale = 6)
    private BigDecimal accuracy;

    @Column(name = "streak_score", updatable = false, precision = 7, scale = 6)
    private BigDecimal streakScore;

    /** Performance before the difficulty credit; null for events recorded before V4. */
    @Column(name = "performance_score", updatable = false, precision = 7, scale = 6)
    private BigDecimal performanceScore;

    /** Difficulty of the quiz that was taken; null for events recorded before V4. */
    @Enumerated(EnumType.STRING)
    @Column(name = "quiz_difficulty", updatable = false, length = 10)
    private Difficulty quizDifficulty;

    /** Credit applied for {@link #quizDifficulty}; null for events recorded before V4 (no credit then). */
    @Column(name = "difficulty_credit", updatable = false, precision = 3, scale = 2)
    private BigDecimal difficultyCredit;

    @Column(name = "attempt_score", updatable = false, precision = 7, scale = 6)
    private BigDecimal attemptScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_difficulty", updatable = false, length = 10)
    private Difficulty previousDifficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_difficulty", updatable = false, length = 10)
    private Difficulty newDifficulty;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 20)
    private DifficultyDecision decision;

    @Column(nullable = false, updatable = false, length = 1000)
    private String reason;

    @Embedded
    private AdaptationParameters parameters;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AdaptationEvent() {
    }

    private AdaptationEvent(long profileId, int epoch, AdaptationEventType type, AdaptationParameters parameters,
            String reason, Instant createdAt) {
        this.profileId = profileId;
        this.epoch = epoch;
        this.type = type;
        this.parameters = parameters;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public static AdaptationEvent attemptCompleted(long profileId, int epoch, long topicId, long attemptId,
            AttemptEvaluation evaluation, BigDecimal previousMastery, BigDecimal newMastery,
            Difficulty previousDifficulty, Difficulty newDifficulty, DifficultyDecision decision,
            AdaptationParameters parameters, String reason, Instant now) {
        AdaptationEvent event = new AdaptationEvent(profileId, epoch, AdaptationEventType.ATTEMPT_COMPLETED,
                parameters, reason, now);
        event.topicId = topicId;
        event.attemptId = attemptId;
        event.accuracy = evaluation.accuracy();
        event.streakScore = evaluation.streakScore();
        event.performanceScore = evaluation.performanceScore();
        event.quizDifficulty = evaluation.quizDifficulty();
        event.difficultyCredit = evaluation.difficultyCredit();
        event.attemptScore = evaluation.attemptScore();
        event.previousMastery = previousMastery;
        event.newMastery = newMastery;
        event.previousDifficulty = previousDifficulty;
        event.newDifficulty = newDifficulty;
        event.decision = decision;
        return event;
    }

    public static AdaptationEvent settingsUpdated(long profileId, int epoch, AdaptationParameters parameters,
            String reason, Instant now) {
        return new AdaptationEvent(profileId, epoch, AdaptationEventType.SETTINGS_UPDATED, parameters, reason, now);
    }

    public static AdaptationEvent reset(long profileId, int newEpoch, AdaptationParameters parameters, String reason,
            Instant now) {
        return new AdaptationEvent(profileId, newEpoch, AdaptationEventType.RESET, parameters, reason, now);
    }

    public Long getId() {
        return id;
    }

    public int getEpoch() {
        return epoch;
    }

    public AdaptationEventType getType() {
        return type;
    }

    public Long getTopicId() {
        return topicId;
    }

    public Long getAttemptId() {
        return attemptId;
    }

    public BigDecimal getPreviousMastery() {
        return previousMastery;
    }

    public BigDecimal getNewMastery() {
        return newMastery;
    }

    public BigDecimal getAccuracy() {
        return accuracy;
    }

    public BigDecimal getStreakScore() {
        return streakScore;
    }

    public BigDecimal getAttemptScore() {
        return attemptScore;
    }

    public BigDecimal getPerformanceScore() {
        return performanceScore;
    }

    public Difficulty getQuizDifficulty() {
        return quizDifficulty;
    }

    public BigDecimal getDifficultyCredit() {
        return difficultyCredit;
    }

    public Difficulty getPreviousDifficulty() {
        return previousDifficulty;
    }

    public Difficulty getNewDifficulty() {
        return newDifficulty;
    }

    public DifficultyDecision getDecision() {
        return decision;
    }

    public String getReason() {
        return reason;
    }

    public AdaptationParameters getParameters() {
        return parameters;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
