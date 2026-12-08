package com.quizforge.generation;

import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.ProviderType;

/**
 * A source of quiz content. Implementations only produce content: validation, retries, persistence,
 * scoring and adaptation are owned by deterministic application services.
 */
public interface QuizGenerationProvider {

    ProviderType type();

    /**
     * @throws InvalidGeneratedContentException when the provider answered but the content is unusable
     *                                          (retryable)
     * @throws QuizGenerationException          when the provider cannot serve the request (not retried here)
     */
    GeneratedQuiz generate(GenerationRequest request);
}
