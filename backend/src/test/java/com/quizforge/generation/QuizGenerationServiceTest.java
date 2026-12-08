package com.quizforge.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.GenerationResult;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.support.TestQuizzes;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class QuizGenerationServiceTest {

    private static final GenerationRequest REQUEST =
            new GenerationRequest("java-core", "Java Core", "", Difficulty.EASY, 3, null);

    @Test
    void returnsValidatedContentFromTheConfiguredProvider() {
        ScriptedProvider provider = new ScriptedProvider(QuizGenerationServiceTest::validQuiz);

        GenerationResult result = service(provider, 2).generate(REQUEST);

        assertThat(result.provider()).isEqualTo(ProviderType.DEMO);
        assertThat(result.quiz().questions()).hasSize(3);
        assertThat(provider.calls).isEqualTo(1);
    }

    @Test
    void retriesOnceWhenTheFirstResponseIsMalformed() {
        ScriptedProvider provider = new ScriptedProvider(
                () -> new GeneratedQuiz(Difficulty.EASY, List.of()),
                QuizGenerationServiceTest::validQuiz);

        GenerationResult result = service(provider, 2).generate(REQUEST);

        assertThat(result.quiz().questions()).hasSize(3);
        assertThat(provider.calls).isEqualTo(2);
    }

    @Test
    void failsWithInvalidOutputAfterExhaustingTheBoundedRetries() {
        ScriptedProvider provider = new ScriptedProvider(() -> {
            throw new InvalidGeneratedContentException(List.of("response does not match the quiz schema"));
        });

        assertThatThrownBy(() -> service(provider, 2).generate(REQUEST))
                .isInstanceOfSatisfying(QuizGenerationException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(ex.code()).isEqualTo("GENERATION_INVALID_OUTPUT");
                    assertThat(ex.getMessage()).doesNotContain("schema");
                });
        assertThat(provider.calls).isEqualTo(2);
    }

    @Test
    void doesNotRetryProviderOutages() {
        ScriptedProvider provider = new ScriptedProvider(() -> {
            throw QuizGenerationException.unavailable(new RuntimeException("connect timed out"));
        });

        assertThatThrownBy(() -> service(provider, 3).generate(REQUEST))
                .isInstanceOfSatisfying(QuizGenerationException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(ex.getMessage()).doesNotContain("connect timed out");
                });
        assertThat(provider.calls).isEqualTo(1);
    }

    @Test
    void failsFastWhenTheConfiguredProviderIsNotAvailable() {
        GenerationProperties anthropic = new GenerationProperties(ProviderType.ANTHROPIC, 2, null);

        assertThatThrownBy(() -> new QuizGenerationService(List.of(new ScriptedProvider()),
                new GeneratedQuizValidator(), anthropic))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ANTHROPIC");
    }

    private static QuizGenerationService service(QuizGenerationProvider provider, int maxAttempts) {
        return new QuizGenerationService(List.of(provider), new GeneratedQuizValidator(),
                new GenerationProperties(ProviderType.DEMO, maxAttempts, null));
    }

    private static GeneratedQuiz validQuiz() {
        return new GeneratedQuiz(Difficulty.EASY, IntStream.rangeClosed(1, 3).mapToObj(TestQuizzes::question).toList());
    }

    /** Provider that plays back scripted responses; the last one repeats. */
    private static final class ScriptedProvider implements QuizGenerationProvider {

        private final Deque<Supplier<GeneratedQuiz>> script;
        private int calls;

        @SafeVarargs
        ScriptedProvider(Supplier<GeneratedQuiz>... responses) {
            this.script = new ArrayDeque<>(List.of(responses));
        }

        @Override
        public ProviderType type() {
            return ProviderType.DEMO;
        }

        @Override
        public GeneratedQuiz generate(GenerationRequest request) {
            calls++;
            Supplier<GeneratedQuiz> next = script.size() > 1 ? script.poll() : script.peek();
            return next.get();
        }
    }
}
