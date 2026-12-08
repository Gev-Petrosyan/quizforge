package com.quizforge.generation.demo;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.generation.QuizGenerationException;
import com.quizforge.generation.QuizGenerationProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Offline provider backed by the curated {@link DemoQuestionBank}. Each generation draws a random
 * subset and shuffles answer order, so regenerating gives a genuinely different quiz without an API key.
 */
@Component
public class DemoQuizGenerationProvider implements QuizGenerationProvider {

    private final DemoQuestionBank questionBank;
    private final RandomGenerator random;

    public DemoQuizGenerationProvider(DemoQuestionBank questionBank, RandomGenerator random) {
        this.questionBank = questionBank;
        this.random = random;
    }

    @Override
    public ProviderType type() {
        return ProviderType.DEMO;
    }

    @Override
    public GeneratedQuiz generate(GenerationRequest request) {
        List<GeneratedQuestion> pool = new ArrayList<>(
                questionBank.questionsFor(request.topicSlug(), request.difficulty()));
        if (pool.size() < request.questionCount()) {
            throw QuizGenerationException.unsupported(
                    "Demo mode has %d %s questions for %s. Choose %d or fewer questions, or enable an AI provider."
                            .formatted(pool.size(), request.difficulty().name().toLowerCase(), request.topicName(),
                                    pool.size()));
        }
        Collections.shuffle(pool, random);
        List<GeneratedQuestion> selected = pool.subList(0, request.questionCount()).stream()
                .map(this::shuffleOptions)
                .toList();
        return new GeneratedQuiz(request.difficulty(), selected);
    }

    private GeneratedQuestion shuffleOptions(GeneratedQuestion question) {
        String correctOption = question.options().get(question.correctOptionIndex());
        List<String> options = new ArrayList<>(question.options());
        Collections.shuffle(options, random);
        return new GeneratedQuestion(question.text(), List.copyOf(options), options.indexOf(correctOption),
                question.explanation(), question.sourceTitle(), question.sourceUrl());
    }
}
