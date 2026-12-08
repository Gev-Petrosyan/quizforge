package com.quizforge.dashboard;

import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
import com.quizforge.adaptation.engine.Decimals;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.service.AdaptationService;
import com.quizforge.adaptation.service.AdaptationSettingsService;
import com.quizforge.adaptation.service.NextQuizRecommender;
import com.quizforge.attempt.dto.AttemptDtos.AttemptSummary;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.repository.AttemptStatistics;
import com.quizforge.attempt.repository.QuizAttemptRepository;
import com.quizforge.attempt.repository.TopicAttemptCount;
import com.quizforge.attempt.service.AttemptService;
import com.quizforge.dashboard.DashboardResponse.BandThresholds;
import com.quizforge.dashboard.DashboardResponse.PopularTopic;
import com.quizforge.dashboard.DashboardResponse.Statistics;
import com.quizforge.topic.service.TopicService;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private static final int RECENT_ATTEMPTS = 5;
    private static final int WEAK_AREAS = 3;
    private static final int POPULAR_TOPICS = 4;

    private final AttemptService attemptService;
    private final QuizAttemptRepository attemptRepository;
    private final AdaptationService adaptationService;
    private final AdaptationSettingsService settingsService;
    private final NextQuizRecommender recommender;
    private final TopicService topicService;

    public DashboardService(AttemptService attemptService, QuizAttemptRepository attemptRepository,
            AdaptationService adaptationService, AdaptationSettingsService settingsService,
            NextQuizRecommender recommender, TopicService topicService) {
        this.attemptService = attemptService;
        this.attemptRepository = attemptRepository;
        this.adaptationService = adaptationService;
        this.settingsService = settingsService;
        this.recommender = recommender;
        this.topicService = topicService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(long profileId) {
        List<TopicMasteryView> masteries = adaptationService.getTopicMasteries(profileId);
        List<TopicMasteryView> practiced = masteries.stream().filter(TopicMasteryView::practiced).toList();
        List<AttemptSummary> recent = attemptService.list(profileId, AttemptStatus.COMPLETED,
                PageRequest.of(0, RECENT_ATTEMPTS)).content();
        AdaptationParameters parameters = settingsService.currentParameters(profileId);
        List<TopicMasteryView> weakAreas = practiced.stream()
                .filter(view -> NextQuizRecommender.isWeak(view, parameters))
                .sorted(Comparator.comparing(TopicMasteryView::mastery))
                .limit(WEAK_AREAS)
                .toList();
        return new DashboardResponse(statistics(profileId, masteries, practiced), recent, masteries, weakAreas,
                NextQuizRecommender.weakAreaThreshold(parameters),
                new BandThresholds(parameters.easyUpperThreshold(), parameters.hardLowerThreshold()),
                recommender.recommend(masteries, parameters).orElse(null), popularTopics());
    }

    private Statistics statistics(long profileId, List<TopicMasteryView> all, List<TopicMasteryView> practiced) {
        AttemptStatistics stats = attemptRepository.statistics(profileId);
        BigDecimal averageAccuracy = stats.totalQuestions() == 0 ? null
                : Decimals.ratio(stats.correctAnswers(), stats.totalQuestions());
        BigDecimal overallMastery = practiced.isEmpty() ? null
                : practiced.stream().map(TopicMasteryView::mastery).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(practiced.size()), Decimals.SCALE, Decimals.ROUNDING);
        return new Statistics(stats.completedAttempts(), averageAccuracy, overallMastery, practiced.size(), all.size(),
                stats.totalDurationSeconds());
    }

    /** Ranked by completed attempts on this instance, then by curated popularity. */
    private List<PopularTopic> popularTopics() {
        Map<Long, Long> attemptsByTopic = attemptRepository.countCompletedByTopic().stream()
                .collect(Collectors.toMap(TopicAttemptCount::topicId, TopicAttemptCount::completedAttempts));
        return topicService.listTopics().stream()
                .map(topic -> new PopularTopic(topic, attemptsByTopic.getOrDefault(topic.id(), 0L)))
                .sorted(Comparator.comparingLong(PopularTopic::completedAttempts).reversed()
                        .thenComparing(popular -> popular.topic().popularity(), Comparator.reverseOrder()))
                .limit(POPULAR_TOPICS)
                .toList();
    }
}
