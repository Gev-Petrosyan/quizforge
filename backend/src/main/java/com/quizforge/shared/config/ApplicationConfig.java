package com.quizforge.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.time.Clock;
import java.util.Random;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    /** Injected wherever "now" matters, so time-dependent logic is testable. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Injected into the demo provider so question selection can be made deterministic in tests. */
    @Bean
    RandomGenerator randomGenerator() {
        // java.util.Random is thread-safe and lives in java.base, so it works on minimal JRE images too.
        return new Random();
    }

    @Bean
    OpenAPI quizForgeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("QuizForge API")
                        .version("1.0.0")
                        .description("""
                                Adaptive quiz platform. Register or sign in via /api/auth, then send the returned \
                                token as "Authorization: Bearer <token>". Every request acts on the signed-in \
                                learner's own profile."""))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
