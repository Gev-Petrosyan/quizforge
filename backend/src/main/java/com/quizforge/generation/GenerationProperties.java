package com.quizforge.generation;

import com.quizforge.generation.GenerationModels.ProviderType;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param maxAttempts total tries when a provider returns content that fails validation
 */
@ConfigurationProperties("quizforge.generation")
public record GenerationProperties(
        @DefaultValue("DEMO") ProviderType provider,
        @DefaultValue("2") int maxAttempts,
        @DefaultValue Anthropic anthropic) {

    public GenerationProperties {
        if (maxAttempts < 1 || maxAttempts > 5) {
            throw new IllegalArgumentException("quizforge.generation.max-attempts must be between 1 and 5");
        }
    }

    /**
     * @param apiKey optional; when blank the SDK resolves credentials itself (ANTHROPIC_API_KEY or an
     *               {@code ant auth login} profile)
     */
    public record Anthropic(
            String apiKey,
            @DefaultValue("claude-opus-5-5") String model,
            @DefaultValue("90s") Duration timeout,
            @DefaultValue("2") int maxRetries,
            @DefaultValue("16000") long maxTokens) {
    }
}
