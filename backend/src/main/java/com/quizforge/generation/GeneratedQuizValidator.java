package com.quizforge.generation;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.GeneratedQuiz;
import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.shared.domain.QuizLimits;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Validates provider output before anything is persisted. Applied to every provider, including the
 * curated demo bank, so all content passes the same gate. Length limits mirror the database columns.
 */
@Component
public class GeneratedQuizValidator {

    static final int MAX_QUESTION_LENGTH = 600;
    static final int MAX_OPTION_LENGTH = 250;
    static final int MAX_EXPLANATION_LENGTH = 1200;
    static final int MAX_SOURCE_TITLE_LENGTH = 200;
    static final int MAX_SOURCE_URL_LENGTH = 500;

    public void validate(GeneratedQuiz quiz, GenerationRequest request) {
        List<String> violations = findViolations(quiz, request);
        if (!violations.isEmpty()) {
            throw new InvalidGeneratedContentException(violations);
        }
    }

    public List<String> findViolations(GeneratedQuiz quiz, GenerationRequest request) {
        List<String> violations = new ArrayList<>();
        if (quiz == null) {
            violations.add("response is empty");
            return violations;
        }
        if (quiz.difficulty() == null) {
            violations.add("difficulty is missing");
        } else if (quiz.difficulty() != request.difficulty()) {
            violations.add("difficulty %s does not match requested %s".formatted(quiz.difficulty(), request.difficulty()));
        }
        if (quiz.questions() == null) {
            violations.add("questions are missing");
            return violations;
        }
        if (quiz.questions().size() != request.questionCount()) {
            violations.add("expected %d questions but received %d".formatted(request.questionCount(),
                    quiz.questions().size()));
        }
        Map<String, Integer> seenQuestionTexts = new HashMap<>();
        for (int i = 0; i < quiz.questions().size(); i++) {
            String label = "question " + (i + 1);
            GeneratedQuestion question = quiz.questions().get(i);
            if (question == null) {
                violations.add(label + " is null");
                continue;
            }
            validateQuestion(label, question, violations);
            if (!isBlank(question.text())) {
                Integer duplicateOf = seenQuestionTexts.putIfAbsent(normalize(question.text()), i + 1);
                if (duplicateOf != null) {
                    violations.add("%s duplicates question %d".formatted(label, duplicateOf));
                }
            }
        }
        return violations;
    }

    private void validateQuestion(String label, GeneratedQuestion question, List<String> violations) {
        requireText(label + " text", question.text(), MAX_QUESTION_LENGTH, violations);
        requireText(label + " explanation", question.explanation(), MAX_EXPLANATION_LENGTH, violations);
        validateOptions(label, question.options(), violations);
        validateCorrectIndex(label, question.correctOptionIndex(), violations);
        if (question.sourceTitle() != null && question.sourceTitle().length() > MAX_SOURCE_TITLE_LENGTH) {
            violations.add(label + " source title is longer than " + MAX_SOURCE_TITLE_LENGTH + " characters");
        }
        if (question.sourceUrl() != null && !isValidHttpUrl(question.sourceUrl())) {
            violations.add(label + " source URL is not a valid http(s) URL");
        }
    }

    private void validateOptions(String label, List<String> options, List<String> violations) {
        if (options == null || options.size() != QuizLimits.OPTIONS_PER_QUESTION) {
            violations.add("%s must have exactly %d options but has %d".formatted(label,
                    QuizLimits.OPTIONS_PER_QUESTION, options == null ? 0 : options.size()));
            return;
        }
        Set<String> distinct = new HashSet<>();
        for (int i = 0; i < options.size(); i++) {
            String option = options.get(i);
            requireText("%s option %d".formatted(label, i + 1), option, MAX_OPTION_LENGTH, violations);
            if (!isBlank(option)) {
                distinct.add(normalize(option));
            }
        }
        long nonBlank = options.stream().filter(option -> !isBlank(option)).count();
        if (distinct.size() != nonBlank) {
            violations.add(label + " options are not unique");
        }
    }

    private static void validateCorrectIndex(String label, Integer index, List<String> violations) {
        if (index == null) {
            violations.add(label + " correct option index is missing");
        } else if (index < 0 || index >= QuizLimits.OPTIONS_PER_QUESTION) {
            violations.add("%s correct option index %d is outside 0-%d".formatted(label, index,
                    QuizLimits.OPTIONS_PER_QUESTION - 1));
        }
    }

    private static void requireText(String field, String value, int maxLength, List<String> violations) {
        if (isBlank(value)) {
            violations.add(field + " is empty");
        } else if (value.length() > maxLength) {
            violations.add(field + " is longer than " + maxLength + " characters");
        }
    }

    static boolean isValidHttpUrl(String value) {
        if (value.isBlank() || value.length() > MAX_SOURCE_URL_LENGTH) {
            return false;
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return uri.isAbsolute() && uri.getHost() != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalize(String value) {
        return value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
