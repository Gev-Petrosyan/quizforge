package com.quizforge.adaptation.service;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.dto.AdaptationDtos.Recommendation;
import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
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
 */
@Service
public class NextQuizRecommender {

    /** Practiced topics below this mastery are reported as weak areas. */
    public static final BigDecimal WEAK_AREA_THRESHOLD = new BigDecimal("0.50");

    private final AdaptationService adaptationService;

    public NextQuizRecommender(AdaptationService adaptationService) {
        this.adaptationService = adaptationService;
    }

    public Optional<Recommendation> recommend(long profileId) {
        return recommend(adaptationService.getTopicMasteries(profileId));
    }

    /** @param masteries all topics, most popular first (as returned by AdaptationService) */
    public Optional<Recommendation> recommend(List<TopicMasteryView> masteries) {
        List<TopicMasteryView> practiced = masteries.stream().filter(TopicMasteryView::practiced).toList();
        Optional<TopicMasteryView> firstUnpracticed = masteries.stream().filter(view -> !view.practiced()).findFirst();
        if (practiced.isEmpty()) {
            return firstUnpracticed.map(view -> toRecommendation(view,
                    "Start with %s, the most popular topic. Your first quiz uses the initial %s difficulty."
                            .formatted(view.topic().name(), view.currentDifficulty())));
        }
        TopicMasteryView weakest = practiced.stream().min(Comparator.comparing(TopicMasteryView::mastery)).orElseThrow();
        if (isWeak(weakest)) {
            return Optional.of(toRecommendation(weakest,
                    "%s is your weakest area (mastery %s). Practicing it at %s difficulty targets the biggest gap."
                            .formatted(weakest.topic().name(), format(weakest.mastery()), weakest.currentDifficulty())));
        }
        if (firstUnpracticed.isPresent()) {
            TopicMasteryView next = firstUnpracticed.get();
            return Optional.of(toRecommendation(next,
                    "All practiced topics are at or above %s mastery. Broaden your coverage with %s."
                            .formatted(format(WEAK_AREA_THRESHOLD), next.topic().name())));
        }
        return Optional.of(toRecommendation(weakest,
                "Every topic is practiced. %s has the lowest mastery (%s); a %s quiz will strengthen it."
                        .formatted(weakest.topic().name(), format(weakest.mastery()), weakest.currentDifficulty())));
    }

    public static boolean isWeak(TopicMasteryView view) {
        return view.practiced() && view.mastery().compareTo(WEAK_AREA_THRESHOLD) < 0;
    }

    private static Recommendation toRecommendation(TopicMasteryView view, String reason) {
        return new Recommendation(view.topic(), view.currentDifficulty(), view.practiced() ? view.mastery() : null,
                reason);
    }
}
