package com.quizforge.attempt.service;

import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.model.QuizOption;
import com.quizforge.quiz.model.QuizQuestion;
import com.quizforge.shared.error.BusinessRuleViolationException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Server-side scoring. The client only sends which option it selected; correctness is always decided
 * here from the stored quiz. Unanswered questions count as incorrect and break the streak.
 */
@Component
public class QuizScoringService {

    public ScoringResult score(Quiz quiz, List<SubmittedAnswer> submittedAnswers) {
        Map<Long, QuizOption> selectedByQuestion = resolveSelections(quiz, submittedAnswers);

        List<QuestionOutcome> outcomes = new ArrayList<>();
        int correctCount = 0;
        int currentStreak = 0;
        int longestStreak = 0;
        for (QuizQuestion question : quiz.getQuestions()) {
            QuizOption selected = selectedByQuestion.get(question.getId());
            boolean correct = selected != null && selected.isCorrect();
            outcomes.add(new QuestionOutcome(question, selected, correct));
            if (correct) {
                correctCount++;
                currentStreak++;
                longestStreak = Math.max(longestStreak, currentStreak);
            } else {
                currentStreak = 0;
            }
        }
        return new ScoringResult(outcomes, correctCount, quiz.getQuestions().size(), longestStreak);
    }

    /** Validates every submitted answer against the quiz and reports all problems at once. */
    private static Map<Long, QuizOption> resolveSelections(Quiz quiz, List<SubmittedAnswer> submittedAnswers) {
        if (submittedAnswers == null || submittedAnswers.isEmpty()) {
            throw new BusinessRuleViolationException("EMPTY_SUBMISSION", "Answer at least one question before submitting.",
                    List.of("answers: no answers were submitted"));
        }
        Map<Long, QuizQuestion> questionsById = new HashMap<>();
        quiz.getQuestions().forEach(question -> questionsById.put(question.getId(), question));

        Map<Long, QuizOption> selections = new HashMap<>();
        List<String> violations = new ArrayList<>();
        for (SubmittedAnswer answer : submittedAnswers) {
            QuizQuestion question = questionsById.get(answer.questionId());
            if (question == null) {
                violations.add("Question %d is not part of this quiz.".formatted(answer.questionId()));
                continue;
            }
            Optional<QuizOption> option = question.findOption(answer.optionId());
            if (option.isEmpty()) {
                violations.add("Option %d does not belong to question %d.".formatted(answer.optionId(),
                        answer.questionId()));
            } else if (selections.putIfAbsent(question.getId(), option.get()) != null) {
                violations.add("Question %d was answered more than once.".formatted(answer.questionId()));
            }
        }
        if (!violations.isEmpty()) {
            throw new BusinessRuleViolationException("INVALID_SUBMISSION", "The submission contains invalid answers.",
                    violations);
        }
        return selections;
    }

    public record SubmittedAnswer(long questionId, long optionId) {
    }

    /** @param selectedOption null when the question was not answered */
    public record QuestionOutcome(QuizQuestion question, QuizOption selectedOption, boolean correct) {
    }

    public record ScoringResult(List<QuestionOutcome> outcomes, int correctCount, int totalQuestions,
            int longestCorrectStreak) {
    }
}
