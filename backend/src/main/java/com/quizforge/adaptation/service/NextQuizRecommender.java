package com.quizforge.adaptation.service;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.dto.AdaptationDtos.Recommendation;
import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
import com.quizforge.adaptation.model.AdaptationParameters;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Deterministic "what next" rule, in priority order:
 * <ol>
 *     <li>nothing practiced yet: the most popular topic;</li>
 *     <li>a weak area exists: the weakest practiced topic;</li>
 *     <li>an unpracticed topic exists: the most popular one, to broaden coverage;</li>
 *     <li>otherwise: the practiced topic with the lowest mastery.</li>
 * </ol>
 * The difficulty is always the topic's current adaptive difficulty.
 *
 * <p>A <b>weak area</b> is a practiced topic whose mastery is below {@code initialMastery}: the learner has shown
 * less than the neutral starting point every topic gets. Tying it to that parameter, instead of a fixed number,
 * keeps weak areas consistent when the learner tunes the algorithm (0.50 with the defaults).
 */
@Service
public class NextQuizRecommender {

    /** Practiced topics below this mastery are reported as weak areas. */
    public static BigDecimal weakAreaThreshold(AdaptationParameters parameters) {
        return parameters.initialMastery();
    }

    public static boolean isWeak(TopicMasteryView view, AdaptationParameters parameters) {
        return view.practiced() && view.mastery().compareTo(weakAreaThreshold(parameters)) < 0;
    }

    /** @param masteries all topics, most popular first (as returned by AdaptationService) */
    public Optional<Recommendation> recommend(List<TopicMasteryView> masteries, AdaptationParameters parameters) {
        List<TopicMasteryView> practiced = masteries.stream().filter(TopicMasteryView::practiced).toList();
        Optional<TopicMasteryView> firstUnpracticed = masteries.stream().filter(view -> !view.practiced()).findFirst();
        if (practiced.isEmpty()) {
            return firstUnpracticed.map(view -> toRecommendation(view,
                    "Start with %s, the most popular topic. Your first quiz uses the initial %s difficulty."
                            .formatted(view.topic().name(), view.currentDifficulty())));
        }

        TopicMasteryView weakest = practiced.stream().min(Comparator.comparing(TopicMasteryView::mastery)).orElseThrow();
        if (isWeak(weakest, parameters)) {
            return Optional.of(toRecommendation(weakest,
                    "%s is your weakest area (mastery %s). Practicing it at %s difficulty targets the biggest gap."
                            .formatted(weakest.topic().name(), format(weakest.mastery()), weakest.currentDifficulty())));
        }
        if (firstUnpracticed.isPresent()) {
            TopicMasteryView next = firstUnpracticed.get();
            return Optional.of(toRecommendation(next,
                    "All practiced topics are at or above %s mastery. Broaden your coverage with %s."
                            .formatted(format(weakAreaThreshold(parameters)), next.topic().name())));
        }
        return Optional.of(toRecommendation(weakest,
                "Every topic is practiced. %s has the lowest mastery (%s); a %s quiz will strengthen it."
                        .formatted(weakest.topic().name(), format(weakest.mastery()), weakest.currentDifficulty())));
    }

    private static Recommendation toRecommendation(TopicMasteryView view, String reason) {
        return new Recommendation(view.topic(), view.currentDifficulty(), view.practiced() ? view.mastery() : null,
                reason);
    }
}
