package com.quizforge.generation;

import com.quizforge.shared.domain.Difficulty;
import java.util.List;

/** Vendor-neutral input and output of quiz generation. */
public final class GenerationModels {

    private GenerationModels() {
    }

    public enum ProviderType {
        DEMO,
        ANTHROPIC
    }

    /**
     * @param sourceContext optional learner-supplied material the questions should be based on; treated
     *                      as untrusted data by AI providers and ignored by the demo provider
     */
    public record GenerationRequest(String topicSlug, String topicName, String topicDescription, Difficulty difficulty,
            int questionCount, String sourceContext) {
    }

    /** Raw provider output. Nothing in it is trusted until {@link GeneratedQuizValidator} accepts it. */
    public record GeneratedQuiz(Difficulty difficulty, List<GeneratedQuestion> questions) {
    }

    public record GeneratedQuestion(String text, List<String> options, Integer correctOptionIndex, String explanation,
            String sourceTitle, String sourceUrl) {
    }

    public record GenerationResult(ProviderType provider, GeneratedQuiz quiz) {
    }
}
