package com.quizforge.quiz.dto;

import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.shared.domain.QuizLimits;
import com.quizforge.topic.dto.TopicRef;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class QuizDtos {

    private QuizDtos() {
    }

    public record GenerateQuizRequest(
            @NotNull @Positive Long topicId,
            @NotNull Difficulty difficulty,
            @NotNull @Min(QuizLimits.MIN_QUESTIONS) @Max(QuizLimits.MAX_QUESTIONS) Integer questionCount,
            @Size(max = QuizLimits.MAX_SOURCE_CONTEXT_LENGTH) String sourceContext) {
    }

    /** A quiz as shown before and during an attempt: it never reveals which option is correct. */
    public record QuizResponse(long id, TopicRef topic, Difficulty difficulty, int questionCount,
            ProviderType provider, Instant createdAt, List<QuestionView> questions) {
    }

    public record QuestionView(long id, int position, String text, List<OptionView> options) {
    }

    public record OptionView(long id, int position, String text) {
    }

    public record GeneratorInfoResponse(ProviderType provider, int minQuestions, int maxQuestions,
            int maxSourceContextLength) {
    }
}
