package com.quizforge.generation.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.generation.GenerationProperties;
import com.quizforge.generation.InvalidGeneratedContentException;
import com.quizforge.generation.QuizGenerationException;
import com.quizforge.generation.QuizGenerationProvider;
import com.quizforge.shared.domain.Difficulty;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Generates quizzes with Claude through the official Anthropic Java SDK. Structured outputs constrain
 * the response to the {@link AiQuiz} schema; the shared validator still checks every semantic rule.
 * The SDK owns timeouts and retries of transient failures (429, 5xx, connection errors) with backoff.
 */
@Component
@ConditionalOnProperty(name = "quizforge.generation.provider", havingValue = "anthropic")
public class AnthropicQuizGenerationProvider implements QuizGenerationProvider {

    private static final Logger log = LoggerFactory.getLogger(AnthropicQuizGenerationProvider.class);

    private final AnthropicClient client;
    private final GenerationProperties.Anthropic settings;

    public AnthropicQuizGenerationProvider(AnthropicClient client, GenerationProperties properties) {
        this.client = client;
        this.settings = properties.anthropic();
    }

    @Override
    public ProviderType type() {
        return ProviderType.ANTHROPIC;
    }

    @Override
    public GeneratedQuiz generate(GenerationRequest request) {
        StructuredMessageCreateParams<AiQuiz> params = MessageCreateParams.builder()
                .model(settings.model())
                .maxTokens(settings.maxTokens())
                .system(QuizPrompt.SYSTEM)
                .addUserMessage(QuizPrompt.user(request))
                // Server-side fallback: if the model declines, the API retries on a fallback model.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .outputConfig(AiQuiz.class)
                .build();
        try {
            StructuredMessage<AiQuiz> response = client.beta().messages().create(params);
            checkStopReason(response);
            AiQuiz quiz = response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(text -> text.text())
                    .findFirst()
                    .orElseThrow(() -> new InvalidGeneratedContentException(List.of("response has no text content")));
            return quiz.toGeneratedQuiz();
        } catch (AnthropicInvalidDataException ex) {
            throw new InvalidGeneratedContentException("response does not match the quiz schema", ex);
        } catch (RateLimitException ex) {
            log.warn("Anthropic rate limit reached after SDK retries: {}", ex.getMessage());
            throw QuizGenerationException.rateLimited(ex);
        } catch (UnauthorizedException | PermissionDeniedException ex) {
            log.error("Anthropic rejected the configured credentials (status {})", ex.statusCode());
            throw QuizGenerationException.misconfigured(ex);
        } catch (AnthropicServiceException ex) {
            log.error("Anthropic request failed with status {}: {}", ex.statusCode(), ex.getMessage());
            throw QuizGenerationException.unavailable(ex);
        } catch (AnthropicIoException ex) {
            log.error("Anthropic request failed with a network error or timeout: {}", ex.getMessage());
            throw QuizGenerationException.unavailable(ex);
        }
    }

    private static void checkStopReason(StructuredMessage<AiQuiz> response) {
        BetaStopReason stopReason = response.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(stopReason)) {
            throw QuizGenerationException.refused();
        }
        if (BetaStopReason.MAX_TOKENS.equals(stopReason)) {
            throw new InvalidGeneratedContentException(List.of("response was truncated at the token limit"));
        }
    }

    /** Response schema sent to the API as a structured-output format. */
    record AiQuiz(
            @JsonPropertyDescription("Must equal the requested difficulty: EASY, MEDIUM or HARD") String difficulty,
            List<AiQuestion> questions) {

        GeneratedQuiz toGeneratedQuiz() {
            List<GeneratedQuestion> converted = questions == null ? null
                    : questions.stream().map(AiQuestion::toGeneratedQuestion).toList();
            return new GeneratedQuiz(parseDifficulty(difficulty), converted);
        }

        private static Difficulty parseDifficulty(String value) {
            try {
                return value == null ? null : Difficulty.valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
    }

    record AiQuestion(
            String text,
            @JsonPropertyDescription("Exactly four distinct answer options") List<String> options,
            @JsonPropertyDescription("Zero-based index of the single correct option") Integer correctOptionIndex,
            String explanation,
            @JsonPropertyDescription("Title of a supporting source, or an empty string") String sourceTitle,
            @JsonPropertyDescription("Absolute https URL of the source, or an empty string") String sourceUrl) {

        GeneratedQuestion toGeneratedQuestion() {
            return new GeneratedQuestion(text, options, correctOptionIndex, explanation, blankToNull(sourceTitle),
                    blankToNull(sourceUrl));
        }

        private static String blankToNull(String value) {
            return value == null || value.isBlank() ? null : value.trim();
        }
    }
}
