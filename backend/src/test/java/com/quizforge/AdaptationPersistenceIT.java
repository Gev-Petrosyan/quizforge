package com.quizforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.adaptation.repository.AdaptationSettingsRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.repository.QuizAttemptRepository;
import com.quizforge.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class AdaptationPersistenceIT extends IntegrationTest {

    private static final long JAVA_CORE = 1L;
    private static final long ALGORITHMS = 2L;
    private static final String RESPONSIVE_WEIGHTS = """
            {"previousMasteryWeight": 0.40, "latestAttemptWeight": 0.60, "accuracyWeight": 0.80,
             "streakWeight": 0.20, "easyUpperThreshold": 0.40, "hardLowerThreshold": 0.75,
             "hysteresisMargin": 0.03, "initialMastery": 0.50}""";

    @Autowired
    private TopicMasteryRepository masteryRepository;
    @Autowired
    private AdaptationSettingsRepository settingsRepository;
    @Autowired
    private QuizAttemptRepository attemptRepository;

    @Test
    void masteryAccumulatesAcrossAttemptsAndDifficultyRisesAfterSustainedSuccess() throws Exception {
        long profile = createProfile();

        // HARD quizzes carry full credit, so a perfect result scores 1.00
        completeQuiz(profile, JAVA_CORE, "HARD", 5, 5);   // 0.625
        completeQuiz(profile, JAVA_CORE, "HARD", 5, 5);   // 0.71875
        JsonNode third = completeQuiz(profile, JAVA_CORE, "HARD", 5, 5);   // 0.7890625, HALF_EVEN -> 0.789062 -> HARD

        assertThat(third.at("/adaptation/newMastery").decimalValue()).isEqualByComparingTo("0.789062");
        assertThat(third.at("/adaptation/newDifficulty").asString()).isEqualTo("HARD");
        mockMvc.perform(as(profile, get("/api/adaptation/topics")))
                .andExpect(jsonPath("$[?(@.topic.slug == 'java-core')].currentDifficulty").value("HARD"))
                .andExpect(jsonPath("$[?(@.topic.slug == 'java-core')].attemptsCount").value(3));
        mockMvc.perform(as(profile, get("/api/adaptation/events")))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].decision").value("INCREASED"));
    }

    @Test
    void changedWeightsArePersistedAndChangeTheNextCalculation() throws Exception {
        long profile = createProfile();

        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content(RESPONSIVE_WEIGHTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parameters.latestAttemptWeight").value(0.6));
        JsonNode result = completeQuiz(profile, JAVA_CORE, "HARD", 5, 5);

        // 0.4 * 0.5 + 0.6 * 1.00 = 0.8
        assertThat(result.at("/adaptation/newMastery").decimalValue()).isEqualByComparingTo("0.8");
        assertThat(result.at("/adaptation/parameters/latestAttemptWeight").decimalValue()).isEqualByComparingTo("0.6");
        assertThat(settingsRepository.findByProfileId(profile).orElseThrow().getParameters().latestAttemptWeight())
                .isEqualByComparingTo("0.6");
        mockMvc.perform(as(profile, get("/api/adaptation/events")))
                .andExpect(jsonPath("$.content[1].type").value("SETTINGS_UPDATED"));
    }

    @Test
    void invalidWeightsAreRejectedAndNothingChanges() throws Exception {
        long profile = createProfile();
        String invalid = RESPONSIVE_WEIGHTS.replace("\"previousMasteryWeight\": 0.40", "\"previousMasteryWeight\": 0.70");

        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content(invalid))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_ADAPTATION_SETTINGS"))
                .andExpect(jsonPath("$.violations[0]")
                        .value("Previous mastery weight and latest attempt weight must add up to 1."));

        mockMvc.perform(as(profile, get("/api/adaptation")))
                .andExpect(jsonPath("$.parameters.latestAttemptWeight").value(0.25));
    }

    @Test
    void resetAfterSeveralAttemptsRestoresTheInitialStateButKeepsAttemptsAndHistory() throws Exception {
        long profile = createProfile();
        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content(RESPONSIVE_WEIGHTS));
        completeQuiz(profile, JAVA_CORE, 4, 4);
        completeQuiz(profile, JAVA_CORE, 4, 0);
        completeQuiz(profile, ALGORITHMS, 3, 3);

        mockMvc.perform(as(profile, post("/api/adaptation/reset")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicsReset").value(2))
                .andExpect(jsonPath("$.epoch").value(2));

        assertThat(masteryRepository.findAllByProfileId(profile)).isEmpty();
        assertThat(attemptRepository.countByProfileIdAndStatus(profile, AttemptStatus.COMPLETED)).isEqualTo(3);
        mockMvc.perform(as(profile, get("/api/adaptation")))
                .andExpect(jsonPath("$.parameters.latestAttemptWeight").value(0.25))
                .andExpect(jsonPath("$.epoch").value(2))
                .andExpect(jsonPath("$.lastResetAt").isNotEmpty());
        mockMvc.perform(as(profile, get("/api/adaptation/topics")))
                .andExpect(jsonPath("$[?(@.practiced == true)]").isEmpty())
                .andExpect(jsonPath("$[0].mastery").value(0.5))
                .andExpect(jsonPath("$[0].currentDifficulty").value("MEDIUM"));
        // 1 settings change + 3 attempts + 1 reset; only the reset is in the new epoch
        mockMvc.perform(as(profile, get("/api/adaptation/events")))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].type").value("RESET"));
        mockMvc.perform(as(profile, get("/api/adaptation/events?currentEpochOnly=true")))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(as(profile, get("/api/dashboard")))
                .andExpect(jsonPath("$.statistics.completedQuizzes").value(3))
                .andExpect(jsonPath("$.statistics.topicsPracticed").value(0));

        JsonNode afterReset = completeQuiz(profile, JAVA_CORE, 4, 4);
        assertThat(afterReset.at("/adaptation/previousMastery").decimalValue()).isEqualByComparingTo("0.5");
        // 0.75 * 0.5 + 0.25 * (1.00 × MEDIUM credit 0.90) = 0.6
        assertThat(afterReset.at("/adaptation/newMastery").decimalValue()).isEqualByComparingTo("0.6");
    }

    @Test
    void weakAreasFollowTheConfiguredInitialMastery() throws Exception {
        long profile = createProfile();
        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content("""
                {"previousMasteryWeight": 0.75, "latestAttemptWeight": 0.25, "accuracyWeight": 0.80,
                 "streakWeight": 0.20, "easyUpperThreshold": 0.40, "hardLowerThreshold": 0.75,
                 "hysteresisMargin": 0.03, "initialMastery": 0.70}""")).andExpect(status().isOk());

        // 0.75 * 0.70 + 0.25 * 0 = 0.525: above the default 0.50, but below this learner's starting point
        completeQuiz(profile, JAVA_CORE, 4, 0);

        mockMvc.perform(as(profile, get("/api/dashboard")))
                .andExpect(jsonPath("$.weakAreaThreshold").value(0.7))
                .andExpect(jsonPath("$.weakAreas.length()").value(1))
                .andExpect(jsonPath("$.weakAreas[0].mastery").value(0.525))
                .andExpect(jsonPath("$.recommendation.topic.id").value(JAVA_CORE));
    }

    @Test
    void theDashboardReportsTheBandThresholdsInForce() throws Exception {
        long profile = createProfile();
        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content("""
                {"previousMasteryWeight": 0.75, "latestAttemptWeight": 0.25, "accuracyWeight": 0.80,
                 "streakWeight": 0.20, "easyUpperThreshold": 0.30, "hardLowerThreshold": 0.85,
                 "hysteresisMargin": 0.03, "initialMastery": 0.50}""")).andExpect(status().isOk());

        // The mastery bars draw these ticks; they must not fall back to the defaults 0.40 / 0.75.
        mockMvc.perform(as(profile, get("/api/dashboard")))
                .andExpect(jsonPath("$.bandThresholds.easyUpperThreshold").value(0.3))
                .andExpect(jsonPath("$.bandThresholds.hardLowerThreshold").value(0.85));
    }

    @Test
    void restoreDefaultsResetsParametersButKeepsMastery() throws Exception {
        long profile = createProfile();
        mockMvc.perform(as(profile, put("/api/adaptation/settings")).content(RESPONSIVE_WEIGHTS));
        completeQuiz(profile, JAVA_CORE, 4, 4);

        mockMvc.perform(as(profile, post("/api/adaptation/settings/restore-defaults")))
                .andExpect(jsonPath("$.parameters.latestAttemptWeight").value(0.25))
                .andExpect(jsonPath("$.epoch").value(1));

        assertThat(masteryRepository.findByProfileIdAndTopicId(profile, JAVA_CORE)).isPresent();
    }
}
