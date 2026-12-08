package com.quizforge.adaptation.model;

import com.quizforge.shared.domain.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

/** Learned mastery of one topic. A missing row means "not practiced since the last reset". */
@Entity
@Table(name = "topic_mastery")
public class TopicMastery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Column(name = "topic_id", nullable = false, updatable = false)
    private long topicId;

    @Column(nullable = false, precision = 7, scale = 6)
    private BigDecimal mastery;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_difficulty", nullable = false, length = 10)
    private Difficulty currentDifficulty;

    @Column(name = "attempts_count", nullable = false)
    private int attemptsCount;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected TopicMastery() {
    }

    public TopicMastery(long profileId, long topicId, BigDecimal initialMastery, Difficulty initialDifficulty,
            Instant now) {
        this.profileId = profileId;
        this.topicId = topicId;
        this.mastery = initialMastery;
        this.currentDifficulty = initialDifficulty;
        this.updatedAt = now;
    }

    public void recordAttempt(BigDecimal newMastery, Difficulty newDifficulty, Instant now) {
        this.mastery = newMastery;
        this.currentDifficulty = newDifficulty;
        this.attemptsCount++;
        this.lastAttemptAt = now;
        this.updatedAt = now;
    }

    public long getTopicId() {
        return topicId;
    }

    public BigDecimal getMastery() {
        return mastery;
    }

    public Difficulty getCurrentDifficulty() {
        return currentDifficulty;
    }

    public int getAttemptsCount() {
        return attemptsCount;
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }
}
