package com.quizforge.generation.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.generation.GeneratedQuizValidator;
import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.QuizGenerationException;
import com.quizforge.shared.domain.Difficulty;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class DemoQuizGenerationProviderTest {

    private static DemoQuestionBank bank;
    private final GeneratedQuizValidator validator = new GeneratedQuizValidator();

    @BeforeAll
    static void loadBank() {
        // Loading also validates every curated question; a malformed entry fails here.
        bank = new DemoQuestionBank(JsonMapper.builder().build(), new GeneratedQuizValidator());
    }

    @Test
    void everyTopicHasEnoughQuestionsForTheMaximumQuizAtEveryDifficulty() {
        for (String topic : List.of("java-core", "algorithms", "sql-databases", "spring-boot", "computer-networks",
                "astronomy")) {
            for (Difficulty difficulty : Difficulty.values()) {
                assertThat(bank.questionsFor(topic, difficulty)).as(topic + "/" + difficulty).hasSizeGreaterThanOrEqualTo(8);
            }
        }
    }

    @Test
    void generatedQuizPassesValidationAndKeepsTheCorrectAnswerAfterShuffling() {
        GenerationRequest request = request("algorithms", Difficulty.HARD, 5);
        GeneratedQuiz quiz = provider(7).generate(request);

        assertThat(validator.findViolations(quiz, request)).isEmpty();
        Map<String, GeneratedQuestion> original = bank.questionsFor("algorithms", Difficulty.HARD).stream()
                .collect(Collectors.toMap(GeneratedQuestion::text, Function.identity()));
        for (GeneratedQuestion question : quiz.questions()) {
            GeneratedQuestion source = original.get(question.text());
            String expectedAnswer = source.options().get(source.correctOptionIndex());
            assertThat(question.options().get(question.correctOptionIndex())).isEqualTo(expectedAnswer);
            assertThat(question.options()).containsExactlyInAnyOrderElementsOf(source.options());
        }
    }

    @Test
    void sameSeedGivesTheSameQuizAndDifferentSeedsVary() {
        GenerationRequest request = request("java-core", Difficulty.MEDIUM, 5);

        assertThat(provider(1).generate(request)).isEqualTo(provider(1).generate(request));
        assertThat(provider(1).generate(request)).isNotEqualTo(provider(2).generate(request));
    }

    @Test
    void explainsWhenTheDemoBankCannotServeTheRequest() {
        assertThatThrownBy(() -> provider(1).generate(request("unknown-topic", Difficulty.EASY, 3)))
                .isInstanceOf(QuizGenerationException.class)
                .hasMessageContaining("Demo mode has 0 easy questions");
    }

    private static DemoQuizGenerationProvider provider(long seed) {
        return new DemoQuizGenerationProvider(bank, new Random(seed));
    }

    private static GenerationRequest request(String slug, Difficulty difficulty, int count) {
        return new GenerationRequest(slug, slug, "", difficulty, count, null);
    }
}
