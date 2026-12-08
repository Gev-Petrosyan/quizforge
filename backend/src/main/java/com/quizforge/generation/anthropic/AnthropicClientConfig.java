package com.quizforge.generation.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.quizforge.generation.GenerationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Created only when {@code quizforge.generation.provider=anthropic}; demo mode never touches the SDK. */
@Configuration
@ConditionalOnProperty(name = "quizforge.generation.provider", havingValue = "anthropic")
public class AnthropicClientConfig {

    private static final Logger log = LoggerFactory.getLogger(AnthropicClientConfig.class);

    @Bean(destroyMethod = "close")
    AnthropicClient anthropicClient(GenerationProperties properties) {
        GenerationProperties.Anthropic settings = properties.anthropic();
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .fromEnv()
                .timeout(settings.timeout())
                .maxRetries(settings.maxRetries());
        if (settings.apiKey() != null && !settings.apiKey().isBlank()) {
            builder.apiKey(settings.apiKey());
        } else {
            // Startup still succeeds: the SDK may find other credentials in the environment. Without any, every
            // generation fails with 503 GENERATION_MISCONFIGURED, so say so now rather than at the first quiz.
            log.warn("quizforge.generation.provider=anthropic but ANTHROPIC_API_KEY is empty; relying on SDK "
                    + "environment credentials. Without them quiz generation will fail; use provider=demo instead.");
        }
        return builder.build();
    }
}
