package com.quizforge.attempt.dto;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationChange;
import com.quizforge.attempt.dto.AttemptDtos.AttemptDetailResponse;
import com.quizforge.attempt.dto.AttemptDtos.AttemptResult;
import com.quizforge.attempt.dto.AttemptDtos.AttemptSummary;
import com.quizforge.attempt.dto.AttemptDtos.ReviewOption;
import com.quizforge.attempt.dto.AttemptDtos.ReviewQuestion;
import com.quizforge.attempt.model.AttemptAnswer;
import com.quizforge.attempt.model.QuizAttempt;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.model.QuizQuestion;
import com.quizforge.topic.dto.TopicRef;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class AttemptMapper {

    private AttemptMapper() {
    }

    public static AttemptDetailResponse toDetail(QuizAttempt attempt, AdaptationChange adaptation) {
        Quiz quiz = attempt.getQuiz();
        boolean reveal = attempt.isCompleted();
        Map<Long, AttemptAnswer> answersByQuestion = attempt.getAnswers().stream()
                .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), Function.identity()));
        return new AttemptDetailResponse(attempt.getId(), attempt.getStatus(), quiz.getId(),
                TopicRef.from(quiz.getTopic()), quiz.getDifficulty(), quiz.getProvider(), attempt.getStartedAt(),
                attempt.getSubmittedAt(), attempt.getDurationSeconds(),
                quiz.getQuestions().stream()
                        .map(question -> toReviewQuestion(question, answersByQuestion.get(question.getId()), reveal))
                        .toList(),
                reveal ? toResult(attempt) : null,
                reveal ? adaptation : null);
    }

    public static AttemptSummary toSummary(QuizAttempt attempt) {
        Quiz quiz = attempt.getQuiz();
        return new AttemptSummary(attempt.getId(), attempt.getStatus(), quiz.getId(), TopicRef.from(quiz.getTopic()),
                quiz.getDifficulty(), attempt.getTotalQuestions(), attempt.getCorrectCount(), attempt.getAccuracy(),
                attempt.getStartedAt(), attempt.getSubmittedAt(), attempt.getDurationSeconds());
    }

    private static ReviewQuestion toReviewQuestion(QuizQuestion question, AttemptAnswer answer, boolean reveal) {
        Long selectedOptionId = answer == null || answer.getSelectedOption() == null ? null
                : answer.getSelectedOption().getId();
        return new ReviewQuestion(question.getId(), question.getPosition(), question.getText(),
                question.getOptions().stream()
                        .map(option -> new ReviewOption(option.getId(), option.getPosition(), option.getText(),
                                reveal ? option.isCorrect() : null))
                        .toList(),
                reveal ? selectedOptionId : null,
                reveal ? answer != null && answer.isCorrect() : null,
                reveal ? question.getExplanation() : null,
                reveal ? question.getSourceTitle() : null,
                reveal ? question.getSourceUrl() : null);
    }

    private static AttemptResult toResult(QuizAttempt attempt) {
        int answered = (int) attempt.getAnswers().stream().filter(answer -> answer.getSelectedOption() != null).count();
        int correct = attempt.getCorrectCount();
        return new AttemptResult(correct, answered - correct, attempt.getTotalQuestions() - answered,
                attempt.getTotalQuestions(), attempt.getAccuracy(), attempt.getLongestStreak(),
                attempt.getAttemptScore());
    }
}
