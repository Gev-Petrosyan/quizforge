package com.quizforge.attempt.model;

import com.quizforge.attempt.service.QuizScoringService.QuestionOutcome;
import com.quizforge.attempt.service.QuizScoringService.ScoringResult;
import com.quizforge.quiz.model.Quiz;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "quiz_attempts")
public class QuizAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false, updatable = false)
    private Quiz quiz;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private AttemptStatus status;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "total_questions", nullable = false, updatable = false)
    private short totalQuestions;

    @Column(name = "correct_count")
    private Short correctCount;

    @Column(name = "longest_streak")
    private Short longestStreak;

    @Column(precision = 7, scale = 6)
    private BigDecimal accuracy;

    @Column(name = "attempt_score", precision = 7, scale = 6)
    private BigDecimal attemptScore;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Version
    private long version;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptAnswer> answers = new ArrayList<>();

    protected QuizAttempt() {
    }

    public static QuizAttempt start(long profileId, Quiz quiz, Instant now) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.profileId = profileId;
        attempt.quiz = quiz;
        attempt.status = AttemptStatus.IN_PROGRESS;
        attempt.startedAt = now;
        attempt.totalQuestions = (short) quiz.getQuestionCount();
        return attempt;
    }

    /** Records the scored answers. Callers check {@link #isCompleted()} first; this is the last line of defence. */
    public void complete(ScoringResult scoring, BigDecimal accuracy, BigDecimal attemptScore, Instant now) {
        if (isCompleted()) {
            throw new IllegalStateException("Attempt " + id + " is already completed");
        }
        for (QuestionOutcome outcome : scoring.outcomes()) {
            answers.add(new AttemptAnswer(this, outcome.question(), outcome.selectedOption(), outcome.correct()));
        }
        this.status = AttemptStatus.COMPLETED;
        this.submittedAt = now;
        this.correctCount = (short) scoring.correctCount();
        this.longestStreak = (short) scoring.longestCorrectStreak();
        this.accuracy = accuracy;
        this.attemptScore = attemptScore;
        this.durationSeconds = (int) Math.max(0, Duration.between(startedAt, now).toSeconds());
    }

    public boolean isCompleted() {
        return status == AttemptStatus.COMPLETED;
    }

    public Long getId() {
        return id;
    }

    public long getProfileId() {
        return profileId;
    }

    public Quiz getQuiz() {
        return quiz;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public Integer getCorrectCount() {
        return correctCount == null ? null : correctCount.intValue();
    }

    public Integer getLongestStreak() {
        return longestStreak == null ? null : longestStreak.intValue();
    }

    public BigDecimal getAccuracy() {
        return accuracy;
    }

    public BigDecimal getAttemptScore() {
        return attemptScore;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public List<AttemptAnswer> getAnswers() {
        return Collections.unmodifiableList(answers);
    }
}
