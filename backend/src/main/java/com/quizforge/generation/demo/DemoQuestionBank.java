package com.quizforge.generation.demo;

import com.quizforge.generation.GeneratedQuizValidator;
import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.shared.domain.Difficulty;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Curated questions used in demo mode, loaded once from {@code demo/question-bank.json}. The whole bank
 * is run through {@link GeneratedQuizValidator} at startup, so a malformed curated question fails the
 * application immediately instead of surfacing in front of a learner.
 */
@Component
public class DemoQuestionBank {

    static final String RESOURCE = "demo/question-bank.json";

    private final Map<String, Map<Difficulty, List<GeneratedQuestion>>> questionsByTopic;

    public DemoQuestionBank(JsonMapper jsonMapper, GeneratedQuizValidator validator) {
        this.questionsByTopic = load(jsonMapper);
        verify(validator);
    }

    public List<GeneratedQuestion> questionsFor(String topicSlug, Difficulty difficulty) {
        return questionsByTopic.getOrDefault(topicSlug, Map.of()).getOrDefault(difficulty, List.of());
    }

    private static Map<String, Map<Difficulty, List<GeneratedQuestion>>> load(JsonMapper jsonMapper) {
        try (InputStream input = new ClassPathResource(RESOURCE).getInputStream()) {
            BankFile file = jsonMapper.readValue(input, BankFile.class);
            return file.topics().entrySet().stream().collect(Collectors.toUnmodifiableMap(
                    Map.Entry::getKey, entry -> toQuestions(entry.getValue())));
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read demo question bank " + RESOURCE, ex);
        }
    }

    private static Map<Difficulty, List<GeneratedQuestion>> toQuestions(Map<Difficulty, List<BankQuestion>> source) {
        Map<Difficulty, List<GeneratedQuestion>> result = new EnumMap<>(Difficulty.class);
        source.forEach((difficulty, questions) -> result.put(difficulty,
                questions.stream().map(BankQuestion::toGeneratedQuestion).toList()));
        return result;
    }

    private void verify(GeneratedQuizValidator validator) {
        List<String> problems = new ArrayList<>();
        questionsByTopic.forEach((slug, byDifficulty) -> byDifficulty.forEach((difficulty, questions) -> {
            GenerationRequest wholePool = new GenerationRequest(slug, slug, "", difficulty, questions.size(), null);
            validator.findViolations(new GeneratedQuiz(difficulty, questions), wholePool)
                    .forEach(violation -> problems.add(slug + "/" + difficulty + ": " + violation));
        }));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Demo question bank is invalid: " + problems);
        }
    }

    record BankFile(Map<String, Map<Difficulty, List<BankQuestion>>> topics) {
    }

    record BankQuestion(String text, List<String> options, Integer correct, String explanation, String sourceTitle,
            String sourceUrl) {

        GeneratedQuestion toGeneratedQuestion() {
            return new GeneratedQuestion(text, options, correct, explanation, sourceTitle, sourceUrl);
        }
    }
}
