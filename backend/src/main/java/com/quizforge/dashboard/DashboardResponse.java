package com.quizforge.dashboard;

import com.quizforge.adaptation.dto.AdaptationDtos.Recommendation;
import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
import com.quizforge.attempt.dto.AttemptDtos.AttemptSummary;
import com.quizforge.topic.dto.TopicResponse;
import java.math.BigDecimal;
import java.util.List;

/**
 * @param weakAreaThreshold practiced topics below this mastery are listed in {@code weakAreas}; it is the
 *                          learner's current initial mastery
 * @param bandThresholds    the learner's current difficulty bands, so mastery bars mark the thresholds in force
 */
public record DashboardResponse(Statistics statistics, List<AttemptSummary> recentAttempts,
        List<TopicMasteryView> topicMastery, List<TopicMasteryView> weakAreas, BigDecimal weakAreaThreshold,
        BandThresholds bandThresholds, Recommendation recommendation, List<PopularTopic> popularTopics) {

    /** Mastery below {@code easyUpperThreshold} is the EASY band, above {@code hardLowerThreshold} the HARD band. */
    public record BandThresholds(BigDecimal easyUpperThreshold, BigDecimal hardLowerThreshold) {
    }

    /**
     * @param averageAccuracy correct answers / questions over all completed quizzes (weighted by quiz length);
     *                        null until the first completed quiz
     * @param overallMastery  mean mastery of practiced topics; null when nothing is practiced
     */
    public record Statistics(long completedQuizzes, BigDecimal averageAccuracy, BigDecimal overallMastery,
            int topicsPracticed, int totalTopics, long totalStudySeconds) {
    }

    /** @param completedAttempts completed attempts by all learners on this instance */
    public record PopularTopic(TopicResponse topic, long completedAttempts) {
    }
}
