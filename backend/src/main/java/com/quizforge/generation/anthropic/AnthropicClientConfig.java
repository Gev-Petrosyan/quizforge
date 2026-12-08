package com.quizforge.generation.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.quizforge.generation.GenerationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Created only when {@code quizforge.generation.provider=anthropic}; demo mode never touches the SDK. */
@Configuration
@ConditionalOnProperty(name = "quizforge.generation.provider", havingValue = "anthropic")
public class AnthropicClientConfig {

    @Bean(destroyMethod = "close")
    AnthropicClient anthropicClient(GenerationProperties properties) {
        GenerationProperties.Anthropic settings = properties.anthropic();
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .fromEnv()
                .timeout(settings.timeout())
                .maxRetries(settings.maxRetries());
        if (settings.apiKey() != null && !settings.apiKey().isBlank()) {
            builder.apiKey(settings.apiKey());
        }
        return builder.build();
    }
}
