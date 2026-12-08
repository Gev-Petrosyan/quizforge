package com.quizforge.attempt.service;

import static com.quizforge.support.TestQuizzes.correctOption;
import static com.quizforge.support.TestQuizzes.quizWithQuestions;
import static com.quizforge.support.TestQuizzes.wrongOption;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.attempt.service.QuizScoringService.ScoringResult;
import com.quizforge.attempt.service.QuizScoringService.SubmittedAnswer;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.shared.error.BusinessRuleViolationException;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuizScoringServiceTest {

    private final QuizScoringService scoring = new QuizScoringService();
    private final Quiz quiz = quizWithQuestions(5);

    @Test
    void allAnswersCorrect() {
        ScoringResult result = scoring.score(quiz, answers(true, true, true, true, true));

        assertThat(result.correctCount()).isEqualTo(5);
        assertThat(result.longestCorrectStreak()).isEqualTo(5);
        assertThat(result.outcomes()).allMatch(QuizScoringService.QuestionOutcome::correct);
    }

    @Test
    void zeroAnswersCorrect() {
        ScoringResult result = scoring.score(quiz, answers(false, false, false, false, false));

        assertThat(result.correctCount()).isZero();
        assertThat(result.longestCorrectStreak()).isZero();
    }

    @Test
    void longestStreakIsTheLongestRunOfConsecutiveCorrectAnswers() {
        ScoringResult result = scoring.score(quiz, answers(true, true, false, true, true));

        assertThat(result.correctCount()).isEqualTo(4);
        assertThat(result.longestCorrectStreak()).isEqualTo(2);
    }

    @Test
    void unansweredQuestionsCountAsIncorrectAndBreakTheStreak() {
        List<SubmittedAnswer> answers = List.of(
                new SubmittedAnswer(1, correctOption(1)),
                new SubmittedAnswer(2, correctOption(2)),
                new SubmittedAnswer(4, correctOption(4)));

        ScoringResult result = scoring.score(quiz, answers);

        assertThat(result.correctCount()).isEqualTo(3);
        assertThat(result.totalQuestions()).isEqualTo(5);
        assertThat(result.longestCorrectStreak()).isEqualTo(2);
        assertThat(result.outcomes().get(2).selectedOption()).isNull();
    }

    @Test
    void rejectsEmptySubmission() {
        assertThatThrownBy(() -> scoring.score(quiz, List.of()))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("EMPTY_SUBMISSION");
    }

    @Test
    void rejectsQuestionOutsideTheQuiz() {
        assertThatThrownBy(() -> scoring.score(quiz, List.of(new SubmittedAnswer(99, 990))))
                .isInstanceOfSatisfying(BusinessRuleViolationException.class, ex ->
                        assertThat(ex.violations()).containsExactly("Question 99 is not part of this quiz."));
    }

    @Test
    void rejectsOptionBelongingToAnotherQuestion() {
        assertThatThrownBy(() -> scoring.score(quiz, List.of(new SubmittedAnswer(1, correctOption(2)))))
                .isInstanceOfSatisfying(BusinessRuleViolationException.class, ex ->
                        assertThat(ex.violations()).containsExactly("Option 20 does not belong to question 1."));
    }

    @Test
    void rejectsTheSameQuestionAnsweredTwice() {
        List<SubmittedAnswer> answers = List.of(new SubmittedAnswer(1, wrongOption(1)),
                new SubmittedAnswer(1, correctOption(1)));

        assertThatThrownBy(() -> scoring.score(quiz, answers))
                .isInstanceOfSatisfying(BusinessRuleViolationException.class, ex ->
                        assertThat(ex.violations()).containsExactly("Question 1 was answered more than once."));
    }

    @Test
    void reportsEveryInvalidAnswerAtOnce() {
        List<SubmittedAnswer> answers = List.of(new SubmittedAnswer(1, 999), new SubmittedAnswer(42, 1));

        assertThatThrownBy(() -> scoring.score(quiz, answers))
                .isInstanceOfSatisfying(BusinessRuleViolationException.class, ex ->
                        assertThat(ex.violations()).hasSize(2));
    }

    private static List<SubmittedAnswer> answers(boolean... correct) {
        return java.util.stream.IntStream.range(0, correct.length)
                .mapToObj(i -> {
                    long questionId = i + 1L;
                    return new SubmittedAnswer(questionId, correct[i] ? correctOption(questionId) : wrongOption(questionId));
                })
                .toList();
    }
}
