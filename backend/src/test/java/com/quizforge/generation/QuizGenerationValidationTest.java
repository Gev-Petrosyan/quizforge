package com.quizforge.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.support.TestQuizzes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuizGenerationValidationTest {

    private static final GenerationRequest REQUEST =
            new GenerationRequest("java-core", "Java Core", "", Difficulty.MEDIUM, 3, null);

    private final GeneratedQuizValidator validator = new GeneratedQuizValidator();

    @Test
    void acceptsWellFormedQuiz() {
        assertThat(validator.findViolations(quiz(validQuestions()), REQUEST)).isEmpty();
    }

    @Test
    void rejectsEmptyResponse() {
        assertThat(validator.findViolations(null, REQUEST)).containsExactly("response is empty");
        assertThat(validator.findViolations(new GeneratedQuiz(Difficulty.MEDIUM, null), REQUEST))
                .containsExactly("questions are missing");
    }

    @Test
    void rejectsWrongNumberOfQuestions() {
        List<GeneratedQuestion> two = validQuestions().subList(0, 2);

        assertThat(validator.findViolations(quiz(two), REQUEST)).contains("expected 3 questions but received 2");
    }

    @Test
    void rejectsMissingOrMismatchedDifficulty() {
        assertThat(validator.findViolations(new GeneratedQuiz(null, validQuestions()), REQUEST))
                .contains("difficulty is missing");
        assertThat(validator.findViolations(new GeneratedQuiz(Difficulty.HARD, validQuestions()), REQUEST))
                .contains("difficulty HARD does not match requested MEDIUM");
    }

    @Test
    void rejectsQuestionsWithoutExactlyFourOptions() {
        assertThat(violationsFor(withOptions(List.of("A", "B", "C"))))
                .contains("question 1 must have exactly 4 options but has 3");
        assertThat(violationsFor(withOptions(null))).contains("question 1 must have exactly 4 options but has 0");
    }

    @Test
    void rejectsDuplicateOptionsIgnoringCaseAndWhitespace() {
        assertThat(violationsFor(withOptions(List.of("Heap", " heap ", "Stack", "Queue"))))
                .contains("question 1 options are not unique");
    }

    @Test
    void rejectsBlankOption() {
        assertThat(violationsFor(withOptions(List.of("A", " ", "C", "D")))).contains("question 1 option 2 is empty");
    }

    @Test
    void rejectsMissingOrOutOfRangeCorrectIndex() {
        GeneratedQuestion base = TestQuizzes.question(1);
        assertThat(violationsFor(copy(base, null))).contains("question 1 correct option index is missing");
        assertThat(violationsFor(copy(base, 4))).contains("question 1 correct option index 4 is outside 0-3");
        assertThat(violationsFor(copy(base, -1))).contains("question 1 correct option index -1 is outside 0-3");
    }

    @Test
    void rejectsBlankQuestionTextAndExplanation() {
        GeneratedQuestion blank = new GeneratedQuestion("  ", List.of("A", "B", "C", "D"), 0, "", null, null);

        assertThat(violationsFor(blank)).contains("question 1 text is empty", "question 1 explanation is empty");
    }

    @Test
    void rejectsOverlongQuestionText() {
        GeneratedQuestion longText = new GeneratedQuestion("x".repeat(601), List.of("A", "B", "C", "D"), 0, "Why", null,
                null);

        assertThat(violationsFor(longText)).contains("question 1 text is longer than 600 characters");
    }

    @Test
    void rejectsDuplicateQuestions() {
        List<GeneratedQuestion> questions = new ArrayList<>(validQuestions());
        questions.set(2, TestQuizzes.question(1));

        assertThat(validator.findViolations(quiz(questions), REQUEST)).contains("question 3 duplicates question 1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://example.com/file", "javascript:alert(1)", "/relative/path", "not a url", "https://"})
    void rejectsInvalidSourceUrls(String url) {
        GeneratedQuestion question = new GeneratedQuestion("Q?", List.of("A", "B", "C", "D"), 0, "Why", "Doc", url);

        assertThat(violationsFor(question)).contains("question 1 source URL is not a valid http(s) URL");
    }

    @Test
    void acceptsValidHttpsSourceUrl() {
        GeneratedQuestion question = new GeneratedQuestion("Q?", List.of("A", "B", "C", "D"), 0, "Why", "Spring docs",
                "https://docs.spring.io/spring-boot/reference/");

        assertThat(violationsFor(question)).isEmpty();
    }

    @Test
    void reportsAllViolationsAndThrowsOnValidate() {
        GeneratedQuestion broken = new GeneratedQuestion("", Arrays.asList("A", "A", null, "D"), 7, null, null, "x");

        assertThatThrownBy(() -> validator.validate(quiz(List.of(broken, broken, broken)), REQUEST))
                .isInstanceOfSatisfying(InvalidGeneratedContentException.class,
                        ex -> assertThat(ex.violations()).hasSizeGreaterThan(5));
    }

    private List<String> violationsFor(GeneratedQuestion question) {
        GenerationRequest single = new GenerationRequest("t", "T", "", Difficulty.MEDIUM, 1, null);
        return validator.findViolations(new GeneratedQuiz(Difficulty.MEDIUM, List.of(question)), single);
    }

    private static GeneratedQuestion withOptions(List<String> options) {
        return new GeneratedQuestion("Q?", options, 0, "Why", null, null);
    }

    private static GeneratedQuestion copy(GeneratedQuestion base, Integer correctIndex) {
        return new GeneratedQuestion(base.text(), base.options(), correctIndex, base.explanation(), null, null);
    }

    private static List<GeneratedQuestion> validQuestions() {
        return IntStream.rangeClosed(1, 3).mapToObj(TestQuizzes::question).toList();
    }

    private static GeneratedQuiz quiz(List<GeneratedQuestion> questions) {
        return new GeneratedQuiz(Difficulty.MEDIUM, questions);
    }
}
