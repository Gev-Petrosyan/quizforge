package com.quizforge.attempt.dto;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationChange;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.topic.dto.TopicRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class AttemptDtos {

    /** Generous upper bound that keeps oversized payloads out without depending on the quiz length. */
    private static final int MAX_ANSWERS = 50;

    private AttemptDtos() {
    }

    public record StartAttemptRequest(@NotNull @Positive Long quizId) {
    }

    /** Questions without an entry are treated as unanswered. */
    public record SubmitAttemptRequest(@NotNull @Size(max = MAX_ANSWERS) List<@Valid @NotNull AnswerRequest> answers) {
    }

    public record AnswerRequest(@NotNull @Positive Long questionId, @NotNull @Positive Long optionId) {
    }

    /**
     * One attempt. While it is in progress, correctness, explanations, result and adaptation are null, so
     * answers are never revealed before submission.
     */
    public record AttemptDetailResponse(long id, AttemptStatus status, long quizId, TopicRef topic,
            Difficulty difficulty, ProviderType provider, Instant startedAt, Instant submittedAt,
            Integer durationSeconds, List<ReviewQuestion> questions, AttemptResult result,
            AdaptationChange adaptation) {
    }

    public record ReviewQuestion(long id, int position, String text, List<ReviewOption> options,
            Long selectedOptionId, Boolean correct, String explanation, String sourceTitle, String sourceUrl) {
    }

    public record ReviewOption(long id, int position, String text, Boolean correct) {
    }

    public record AttemptResult(int correctCount, int incorrectCount, int unansweredCount, int totalQuestions,
            BigDecimal accuracy, int longestStreak, BigDecimal attemptScore) {
    }

    public record AttemptSummary(long id, AttemptStatus status, long quizId, TopicRef topic, Difficulty difficulty,
            int totalQuestions, Integer correctCount, BigDecimal accuracy, Instant startedAt, Instant submittedAt,
            Integer durationSeconds) {
    }
}
