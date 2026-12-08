package com.quizforge.generation;

import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.GenerationResult;
import com.quizforge.generation.GenerationModels.ProviderType;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs the configured provider and accepts its output only after validation. Invalid content is
 * retried a bounded number of times; transport failures are not, because the SDK already retries
 * them with backoff and repeating here would multiply the wait for the learner.
 */
@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);

    private final QuizGenerationProvider provider;
    private final GeneratedQuizValidator validator;
    private final int maxAttempts;

    public QuizGenerationService(List<QuizGenerationProvider> providers, GeneratedQuizValidator validator,
            GenerationProperties properties) {
        this.provider = providers.stream()
                .filter(candidate -> candidate.type() == properties.provider())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No quiz generation provider is available for " + properties.provider()));
        this.validator = validator;
        this.maxAttempts = properties.maxAttempts();
        log.info("Quiz generation provider: {}", provider.type());
    }

    public ProviderType activeProvider() {
        return provider.type();
    }

    public GenerationResult generate(GenerationRequest request) {
        InvalidGeneratedContentException lastFailure = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                GeneratedQuiz quiz = provider.generate(request);
                validator.validate(quiz, request);
                return new GenerationResult(provider.type(), quiz);
            } catch (InvalidGeneratedContentException ex) {
                lastFailure = ex;
                log.warn("Provider {} returned invalid quiz content (attempt {}/{}): {}", provider.type(), attempt,
                        maxAttempts, ex.violations());
            }
        }
        throw QuizGenerationException.invalidOutput(lastFailure);
    }
}
