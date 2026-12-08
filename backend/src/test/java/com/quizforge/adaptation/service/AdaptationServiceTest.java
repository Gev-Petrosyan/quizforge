package com.quizforge.adaptation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationChange;
import com.quizforge.adaptation.engine.AdaptationAlgorithm;
import com.quizforge.adaptation.engine.DifficultyPolicy;
import com.quizforge.adaptation.model.AdaptationEvent;
import com.quizforge.adaptation.model.AdaptationEventType;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.AdaptationSettings;
import com.quizforge.adaptation.model.DifficultyDecision;
import com.quizforge.adaptation.model.TopicMastery;
import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import com.quizforge.adaptation.service.AdaptationService.CompletedAttempt;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.topic.service.TopicService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdaptationServiceTest {

    private static final long PROFILE = 7L;
    private static final long TOPIC = 3L;
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private AdaptationSettingsService settingsService;
    @Mock
    private TopicMasteryRepository masteryRepository;
    @Mock
    private AdaptationEventRepository eventRepository;
    @Mock
    private TopicService topicService;

    private AdaptationService service;
    private AdaptationSettings settings;

    @BeforeEach
    void setUp() {
        service = new AdaptationService(settingsService, masteryRepository, eventRepository, topicService,
                new AdaptationAlgorithm(), new DifficultyPolicy(), Clock.fixed(NOW, ZoneOffset.UTC));
        settings = new AdaptationSettings(PROFILE, NOW);
        when(settingsService.lockSettings(PROFILE)).thenReturn(settings);
    }

    @Test
    void firstAttemptOnATopicStartsFromTheInitialMasteryAndDifficulty() {
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.empty());

        AdaptationChange change = service.applyCompletedAttempt(attempt(4, 5, 3));

        assertThat(change.previousMastery()).isEqualByComparingTo("0.5");
        assertThat(change.previousDifficulty()).isEqualTo(Difficulty.MEDIUM);
        // performance 0.76 on a MEDIUM quiz (credit 0.90) -> attempt score 0.684
        assertThat(change.performanceScore()).isEqualByComparingTo("0.76");
        assertThat(change.quizDifficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(change.difficultyCredit()).isEqualByComparingTo("0.90");
        assertThat(change.attemptScore()).isEqualByComparingTo("0.684");
        // 0.75 * 0.50 + 0.25 * 0.684 = 0.546
        assertThat(change.newMastery()).isEqualByComparingTo("0.546");
        assertThat(change.decision()).isEqualTo(DifficultyDecision.UNCHANGED);

        TopicMastery saved = savedMastery();
        assertThat(saved.getMastery()).isEqualByComparingTo("0.546");
        assertThat(saved.getAttemptsCount()).isEqualTo(1);
        assertThat(saved.getLastAttemptAt()).isEqualTo(NOW);
    }

    @Test
    void recordsAnExplainedEventWithTheParametersThatWereUsed() {
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.empty());

        service.applyCompletedAttempt(attempt(4, 5, 3));

        AdaptationEvent event = savedEvent();
        assertThat(event.getType()).isEqualTo(AdaptationEventType.ATTEMPT_COMPLETED);
        assertThat(event.getEpoch()).isEqualTo(1);
        assertThat(event.getAttemptId()).isEqualTo(42L);
        assertThat(event.getAccuracy()).isEqualByComparingTo("0.8");
        assertThat(event.getStreakScore()).isEqualByComparingTo("0.6");
        assertThat(event.getPerformanceScore()).isEqualByComparingTo("0.76");
        assertThat(event.getQuizDifficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(event.getDifficultyCredit()).isEqualByComparingTo("0.90");
        assertThat(event.getAttemptScore()).isEqualByComparingTo("0.684");
        assertThat(event.getParameters()).isEqualTo(AdaptationParameters.DEFAULTS);
        assertThat(event.getReason()).contains("4 of 5 correct", "performance 0.76", "A MEDIUM quiz counts 0.90",
                "attempt score is 0.684", "Mastery 0.50 → 0.546", "stays MEDIUM");
    }

    @Test
    void easyQuizzesEarnLessCreditThanTheSameResultOnHarderOnes() {
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.empty());

        AdaptationChange change = service.applyCompletedAttempt(attempt(5, 5, 5, Difficulty.EASY));

        // perfect performance 1.00 × EASY credit 0.65 -> 0.75 * 0.50 + 0.25 * 0.65 = 0.5375
        assertThat(change.performanceScore()).isEqualByComparingTo("1");
        assertThat(change.attemptScore()).isEqualByComparingTo("0.65");
        assertThat(change.newMastery()).isEqualByComparingTo("0.5375");
    }

    @Test
    void changedWeightsInfluenceTheNextCalculation() {
        settings.changeParameters(masteryWeights("0.40", "0.60"), NOW);
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.empty());

        AdaptationChange change = service.applyCompletedAttempt(attempt(5, 5, 5, Difficulty.HARD));

        // HARD has full credit: 0.4 * 0.5 + 0.6 * 1.0 = 0.8 instead of 0.625 with the default weights
        assertThat(change.newMastery()).isEqualByComparingTo("0.8");
        assertThat(change.newDifficulty()).isEqualTo(Difficulty.HARD);
        assertThat(savedEvent().getParameters().latestAttemptWeight()).isEqualByComparingTo("0.60");
    }

    @Test
    void updatesExistingMasteryAndCanLowerDifficulty() {
        TopicMastery existing = new TopicMastery(PROFILE, TOPIC, new BigDecimal("0.45"), Difficulty.MEDIUM, NOW);
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.of(existing));

        AdaptationChange change = service.applyCompletedAttempt(attempt(0, 5, 0));

        // 0.75 * 0.45 + 0.25 * 0 = 0.3375, below 0.40 - 0.03
        assertThat(change.newMastery()).isEqualByComparingTo("0.3375");
        assertThat(change.newDifficulty()).isEqualTo(Difficulty.EASY);
        assertThat(change.decision()).isEqualTo(DifficultyDecision.DECREASED);
        assertThat(existing.getCurrentDifficulty()).isEqualTo(Difficulty.EASY);
    }

    @Test
    void eventsAreTaggedWithTheCurrentEpochAfterAReset() {
        settings.reset(NOW);
        when(masteryRepository.findByProfileIdAndTopicId(PROFILE, TOPIC)).thenReturn(Optional.empty());

        service.applyCompletedAttempt(attempt(3, 5, 2));

        assertThat(savedEvent().getEpoch()).isEqualTo(2);
    }

    /** A MEDIUM quiz: the difficulty a new topic starts at, so the learner follows the recommendation. */
    private static CompletedAttempt attempt(int correct, int total, int streak) {
        return attempt(correct, total, streak, Difficulty.MEDIUM);
    }

    private static CompletedAttempt attempt(int correct, int total, int streak, Difficulty quizDifficulty) {
        return new CompletedAttempt(PROFILE, TOPIC, 42L, quizDifficulty, correct, total, streak);
    }

    private TopicMastery savedMastery() {
        ArgumentCaptor<TopicMastery> captor = ArgumentCaptor.forClass(TopicMastery.class);
        verify(masteryRepository).save(captor.capture());
        return captor.getValue();
    }

    private AdaptationEvent savedEvent() {
        ArgumentCaptor<AdaptationEvent> captor = ArgumentCaptor.forClass(AdaptationEvent.class);
        verify(eventRepository).save(captor.capture());
        return captor.getValue();
    }

    private static AdaptationParameters masteryWeights(String previous, String latest) {
        AdaptationParameters d = AdaptationParameters.DEFAULTS;
        return new AdaptationParameters(new BigDecimal(previous), new BigDecimal(latest), d.accuracyWeight(),
                d.streakWeight(), d.easyUpperThreshold(), d.hardLowerThreshold(), d.hysteresisMargin(),
                d.initialMastery());
    }
}
