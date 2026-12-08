package com.quizforge.adaptation.service;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.dto.AdaptationDtos.ParametersDto;
import com.quizforge.adaptation.dto.AdaptationDtos.ResetResponse;
import com.quizforge.adaptation.engine.DifficultyPolicy;
import com.quizforge.adaptation.model.AdaptationEvent;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.AdaptationSettings;
import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Returns adaptation to its initial state in one transaction:
 * <ul>
 *     <li>parameters are restored to {@link AdaptationParameters#DEFAULTS};</li>
 *     <li>all topic mastery rows are deleted, so every topic is back at the initial mastery and difficulty;</li>
 *     <li>a new epoch starts. Earlier events stay in the history, tagged with their epoch;</li>
 *     <li>quiz attempts are not touched: they remain in the attempt history and dashboard statistics.</li>
 * </ul>
 */
@Service
public class AdaptationResetService {

    private final AdaptationSettingsService settingsService;
    private final TopicMasteryRepository masteryRepository;
    private final AdaptationEventRepository eventRepository;
    private final DifficultyPolicy difficultyPolicy;
    private final Clock clock;

    public AdaptationResetService(AdaptationSettingsService settingsService, TopicMasteryRepository masteryRepository,
            AdaptationEventRepository eventRepository, DifficultyPolicy difficultyPolicy, Clock clock) {
        this.settingsService = settingsService;
        this.masteryRepository = masteryRepository;
        this.eventRepository = eventRepository;
        this.difficultyPolicy = difficultyPolicy;
        this.clock = clock;
    }

    @Transactional
    public ResetResponse reset(long profileId) {
        Instant now = clock.instant();
        AdaptationSettings settings = settingsService.lockSettings(profileId);
        int topicsReset = masteryRepository.deleteAllByProfileId(profileId);
        // The bulk delete cleared the persistence context; re-acquire the (still locked) settings row.
        settings = settingsService.lockSettings(profileId);
        settings.reset(now);

        AdaptationParameters defaults = settings.getParameters();
        String message = ("Adaptation reset: mastery cleared for %d %s, so every topic starts again at %s mastery "
                + "and %s difficulty. Parameters were restored to their initial values. Quiz attempts and "
                + "earlier adaptation history were kept; history before this reset belongs to epoch %d.")
                .formatted(topicsReset, topicsReset == 1 ? "topic" : "topics", format(defaults.initialMastery()),
                        difficultyPolicy.initialDifficulty(defaults), settings.getEpoch() - 1);
        eventRepository.save(AdaptationEvent.reset(profileId, settings.getEpoch(), defaults, message, now));
        return new ResetResponse(topicsReset, settings.getEpoch(), ParametersDto.from(defaults), message);
    }
}
