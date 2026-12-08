package com.quizforge.adaptation.service;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationChange;
import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationEventView;
import com.quizforge.adaptation.dto.AdaptationDtos.ParametersDto;
import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
import com.quizforge.adaptation.engine.AdaptationAlgorithm;
import com.quizforge.adaptation.engine.AdaptationAlgorithm.AttemptEvaluation;
import com.quizforge.adaptation.engine.DifficultyPolicy;
import com.quizforge.adaptation.engine.DifficultyPolicy.DifficultySelection;
import com.quizforge.adaptation.model.AdaptationEvent;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.AdaptationSettings;
import com.quizforge.adaptation.model.TopicMastery;
import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.shared.web.PageResponse;
import com.quizforge.topic.dto.TopicRef;
import com.quizforge.topic.model.Topic;
import com.quizforge.topic.service.TopicService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Applies completed attempts to mastery and difficulty, and exposes the learned state. */
@Service
public class AdaptationService {

    private final AdaptationSettingsService settingsService;
    private final TopicMasteryRepository masteryRepository;
    private final AdaptationEventRepository eventRepository;
    private final TopicService topicService;
    private final AdaptationAlgorithm algorithm;
    private final DifficultyPolicy difficultyPolicy;
    private final Clock clock;

    public AdaptationService(AdaptationSettingsService settingsService, TopicMasteryRepository masteryRepository,
            AdaptationEventRepository eventRepository, TopicService topicService, AdaptationAlgorithm algorithm,
            DifficultyPolicy difficultyPolicy, Clock clock) {
        this.settingsService = settingsService;
        this.masteryRepository = masteryRepository;
        this.eventRepository = eventRepository;
        this.topicService = topicService;
        this.algorithm = algorithm;
        this.difficultyPolicy = difficultyPolicy;
        this.clock = clock;
    }

    /**
     * Must run inside the caller's transaction (attempt completion), so scoring, the mastery update and the
     * audit event commit or roll back together.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AdaptationChange applyCompletedAttempt(CompletedAttempt attempt) {
        AdaptationSettings settings = settingsService.lockSettings(attempt.profileId());
        AdaptationParameters parameters = settings.getParameters();
        Instant now = clock.instant();

        TopicMastery mastery = masteryRepository.findByProfileIdAndTopicId(attempt.profileId(), attempt.topicId())
                .orElseGet(() -> new TopicMastery(attempt.profileId(), attempt.topicId(),
                        parameters.initialMastery(), difficultyPolicy.initialDifficulty(parameters), now));
        BigDecimal previousMastery = mastery.getMastery();
        Difficulty previousDifficulty = mastery.getCurrentDifficulty();

        AttemptEvaluation evaluation = algorithm.evaluateAttempt(attempt.correctAnswers(), attempt.totalQuestions(),
                attempt.longestCorrectStreak(), attempt.quizDifficulty(), parameters);
        BigDecimal newMastery = algorithm.updateMastery(previousMastery, evaluation.attemptScore(), parameters);
        DifficultySelection selection = difficultyPolicy.select(previousDifficulty, newMastery, parameters);

        mastery.recordAttempt(newMastery, selection.newDifficulty(), now);
        masteryRepository.save(mastery);

        String reason = explain(evaluation, previousMastery, newMastery, parameters, selection);
        eventRepository.save(AdaptationEvent.attemptCompleted(attempt.profileId(), settings.getEpoch(),
                attempt.topicId(), attempt.attemptId(), evaluation, previousMastery, newMastery, previousDifficulty,
                selection.newDifficulty(), selection.decision(), parameters, reason, now));

        return new AdaptationChange(evaluation.accuracy(), evaluation.streakScore(), evaluation.performanceScore(),
                evaluation.quizDifficulty(), evaluation.difficultyCredit(), evaluation.attemptScore(), previousMastery,
                newMastery, previousDifficulty, selection.newDifficulty(), selection.decision(), reason,
                ParametersDto.from(parameters));
    }

    /** Mastery for every topic, including unpracticed topics at the initial mastery. */
    @Transactional(readOnly = true)
    public List<TopicMasteryView> getTopicMasteries(long profileId) {
        AdaptationParameters parameters = settingsService.currentParameters(profileId);
        Map<Long, TopicMastery> masteryByTopic = masteryRepository.findAllByProfileId(profileId).stream()
                .collect(Collectors.toMap(TopicMastery::getTopicId, Function.identity()));
        return topicService.findAllTopics().stream()
                .map(topic -> toView(topic, masteryByTopic.get(topic.getId()), parameters))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AdaptationEventView> getEvents(long profileId, Long topicId, boolean currentEpochOnly,
            Pageable pageable) {
        Integer epoch = currentEpochOnly ? settingsService.getOverview(profileId).epoch() : null;
        Map<Long, Topic> topics = topicsById();
        return PageResponse.from(eventRepository.search(profileId, topicId, epoch, pageable),
                event -> toView(event, topics));
    }

    @Transactional(readOnly = true)
    public Optional<AdaptationChange> findChangeForAttempt(long profileId, long attemptId) {
        return eventRepository.findByAttemptIdAndProfileId(attemptId, profileId)
                .map(event -> new AdaptationChange(event.getAccuracy(), event.getStreakScore(),
                        event.getPerformanceScore(), event.getQuizDifficulty(), event.getDifficultyCredit(),
                        event.getAttemptScore(), event.getPreviousMastery(), event.getNewMastery(),
                        event.getPreviousDifficulty(), event.getNewDifficulty(), event.getDecision(),
                        event.getReason(), ParametersDto.from(event.getParameters())));
    }

    private TopicMasteryView toView(Topic topic, TopicMastery mastery, AdaptationParameters parameters) {
        if (mastery == null) {
            Difficulty initial = difficultyPolicy.initialDifficulty(parameters);
            return new TopicMasteryView(TopicRef.from(topic), topic.getCategory(), parameters.initialMastery(),
                    initial, initial, 0, null, false);
        }
        return new TopicMasteryView(TopicRef.from(topic), topic.getCategory(), mastery.getMastery(),
                mastery.getCurrentDifficulty(), difficultyPolicy.bandFor(mastery.getMastery(), parameters),
                mastery.getAttemptsCount(), mastery.getLastAttemptAt(), true);
    }

    private static AdaptationEventView toView(AdaptationEvent event, Map<Long, Topic> topics) {
        TopicRef topic = event.getTopicId() == null ? null : TopicRef.from(topics.get(event.getTopicId()));
        return new AdaptationEventView(event.getId(), event.getType(), event.getEpoch(), topic, event.getAttemptId(),
                event.getPreviousMastery(), event.getNewMastery(), event.getAccuracy(), event.getStreakScore(),
                event.getPerformanceScore(), event.getQuizDifficulty(), event.getDifficultyCredit(),
                event.getAttemptScore(), event.getPreviousDifficulty(), event.getNewDifficulty(),
                event.getDecision(), event.getReason(), ParametersDto.from(event.getParameters()),
                event.getCreatedAt());
    }

    private Map<Long, Topic> topicsById() {
        return topicService.findAllTopics().stream().collect(Collectors.toMap(Topic::getId, Function.identity()));
    }

    static String explain(AttemptEvaluation evaluation, BigDecimal previousMastery, BigDecimal newMastery,
            AdaptationParameters p, DifficultySelection selection) {
        return ("%d of %d correct (accuracy %s) with a longest streak of %d (streak score %s) gives performance "
                + "%s = %s × %s + %s × %s. %s %s quiz counts %s of it, so the attempt score is %s. "
                + "Mastery %s → %s = %s × %s + %s × %s. %s").formatted(
                evaluation.correctAnswers(), evaluation.totalQuestions(), format(evaluation.accuracy()),
                evaluation.longestCorrectStreak(), format(evaluation.streakScore()),
                format(evaluation.performanceScore()), format(p.accuracyWeight()), format(evaluation.accuracy()),
                format(p.streakWeight()), format(evaluation.streakScore()),
                evaluation.quizDifficulty() == Difficulty.EASY ? "An" : "A", evaluation.quizDifficulty(),
                format(evaluation.difficultyCredit()), format(evaluation.attemptScore()),
                format(previousMastery), format(newMastery), format(p.previousMasteryWeight()),
                format(previousMastery), format(p.latestAttemptWeight()), format(evaluation.attemptScore()),
                selection.explanation());
    }

    /** Input from the attempt module, decoupled from its entities. */
    public record CompletedAttempt(long profileId, long topicId, long attemptId, Difficulty quizDifficulty,
            int correctAnswers, int totalQuestions, int longestCorrectStreak) {
    }
}
