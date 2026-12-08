package com.quizforge.support;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.model.QuizQuestion;
import com.quizforge.shared.domain.Difficulty;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.test.util.ReflectionTestUtils;

/** Builds in-memory quizzes with deterministic ids for unit tests: question n has id n, its options n*10+0..3. */
public final class TestQuizzes {

    private TestQuizzes() {
    }

    /** A quiz whose correct option is always at position 0. */
    public static Quiz quizWithQuestions(int count) {
        List<GeneratedQuestion> questions = IntStream.rangeClosed(1, count)
                .mapToObj(TestQuizzes::question)
                .toList();
        Quiz quiz = Quiz.create(1L, null, Difficulty.MEDIUM, ProviderType.DEMO, questions, Instant.EPOCH);
        for (QuizQuestion question : quiz.getQuestions()) {
            long questionId = question.getPosition() + 1L;
            ReflectionTestUtils.setField(question, "id", questionId);
            question.getOptions().forEach(option ->
                    ReflectionTestUtils.setField(option, "id", questionId * 10 + option.getPosition()));
        }
        return quiz;
    }

    public static long correctOption(long questionId) {
        return questionId * 10;
    }

    public static long wrongOption(long questionId) {
        return questionId * 10 + 1;
    }

    public static GeneratedQuestion question(int n) {
        return new GeneratedQuestion("Question " + n + "?", List.of("Right " + n, "Wrong A", "Wrong B", "Wrong C"), 0,
                "Because " + n + ".", null, null);
    }
}
