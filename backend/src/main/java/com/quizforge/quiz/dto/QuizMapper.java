package com.quizforge.quiz.dto;

import com.quizforge.quiz.dto.QuizDtos.OptionView;
import com.quizforge.quiz.dto.QuizDtos.QuestionView;
import com.quizforge.quiz.dto.QuizDtos.QuizResponse;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.model.QuizQuestion;
import com.quizforge.topic.dto.TopicRef;

public final class QuizMapper {

    private QuizMapper() {
    }

    public static QuizResponse toResponse(Quiz quiz) {
        return new QuizResponse(quiz.getId(), TopicRef.from(quiz.getTopic()), quiz.getDifficulty(),
                quiz.getQuestionCount(), quiz.getProvider(), quiz.getCreatedAt(),
                quiz.getQuestions().stream().map(QuizMapper::toQuestionView).toList());
    }

    private static QuestionView toQuestionView(QuizQuestion question) {
        return new QuestionView(question.getId(), question.getPosition(), question.getText(),
                question.getOptions().stream()
                        .map(option -> new OptionView(option.getId(), option.getPosition(), option.getText()))
                        .toList());
    }
}
