package com.quizforge.adaptation.service;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationOverviewResponse;
import com.quizforge.adaptation.dto.AdaptationDtos.ParametersDto;
import com.quizforge.adaptation.engine.DifficultyPolicy;
import com.quizforge.adaptation.model.AdaptationEvent;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.AdaptationSettings;
import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.AdaptationSettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdaptationSettingsService {

    private static final List<ParameterField> FIELDS = List.of(
            new ParameterField("previous mastery weight", AdaptationParameters::previousMasteryWeight),
            new ParameterField("latest attempt weight", AdaptationParameters::latestAttemptWeight),
            new ParameterField("accuracy weight", AdaptationParameters::accuracyWeight),
            new ParameterField("streak weight", AdaptationParameters::streakWeight),
            new ParameterField("EASY threshold", AdaptationParameters::easyUpperThreshold),
            new ParameterField("HARD threshold", AdaptationParameters::hardLowerThreshold),
            new ParameterField("hysteresis margin", AdaptationParameters::hysteresisMargin),
            new ParameterField("initial mastery", AdaptationParameters::initialMastery));

    private final AdaptationSettingsRepository settingsRepository;
    private final AdaptationEventRepository eventRepository;
    private final AdaptationParametersValidator validator;
    private final DifficultyPolicy difficultyPolicy;
    private final Clock clock;

    public AdaptationSettingsService(AdaptationSettingsRepository settingsRepository,
            AdaptationEventRepository eventRepository, AdaptationParametersValidator validator,
            DifficultyPolicy difficultyPolicy, Clock clock) {
        this.settingsRepository = settingsRepository;
        this.eventRepository = eventRepository;
        this.validator = validator;
        this.difficultyPolicy = difficultyPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdaptationOverviewResponse getOverview(long profileId) {
        return toOverview(settingsRepository.findByProfileId(profileId)
                .orElseGet(() -> new AdaptationSettings(profileId, clock.instant())));
    }

    /** Parameters in force for read-only calculations; the defaults when the profile has no settings yet. */
    @Transactional(readOnly = true)
    public AdaptationParameters currentParameters(long profileId) {
        return settingsRepository.findByProfileId(profileId)
                .map(AdaptationSettings::getParameters)
                .orElse(AdaptationParameters.DEFAULTS);
    }

    /** Gives a new account its default parameters, inside the registration transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void initializeFor(long profileId) {
        settingsRepository.save(new AdaptationSettings(profileId, clock.instant()));
    }

    /**
     * Locks (creating on first use) the profile's settings row. Every adaptation write acquires this lock
     * first, so concurrent attempt completions, settings changes and resets of one profile are serialized.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AdaptationSettings lockSettings(long profileId) {
        return settingsRepository.findByProfileIdForUpdate(profileId)
                .orElseGet(() -> settingsRepository.saveAndFlush(new AdaptationSettings(profileId, clock.instant())));
    }

    @Transactional
    public AdaptationOverviewResponse updateParameters(long profileId, AdaptationParameters requested) {
        validator.validate(requested);
        AdaptationSettings settings = lockSettings(profileId);
        AdaptationParameters previous = settings.getParameters();
        if (!previous.sameValuesAs(requested)) {
            settings.changeParameters(requested, clock.instant());
            eventRepository.save(AdaptationEvent.settingsUpdated(profileId, settings.getEpoch(), requested,
                    describeChanges(previous, requested), clock.instant()));
        }
        return toOverview(settings);
    }

    @Transactional
    public AdaptationOverviewResponse restoreDefaults(long profileId) {
        return updateParameters(profileId, AdaptationParameters.DEFAULTS);
    }

    private AdaptationOverviewResponse toOverview(AdaptationSettings settings) {
        return new AdaptationOverviewResponse(ParametersDto.from(settings.getParameters()),
                ParametersDto.from(AdaptationParameters.DEFAULTS),
                difficultyPolicy.initialDifficulty(settings.getParameters()), settings.getEpoch(),
                settings.getLastResetAt(), settings.getUpdatedAt());
    }

    static String describeChanges(AdaptationParameters before, AdaptationParameters after) {
        List<String> changes = new ArrayList<>();
        for (ParameterField field : FIELDS) {
            BigDecimal oldValue = field.getter().apply(before);
            BigDecimal newValue = field.getter().apply(after);
            if (oldValue.compareTo(newValue) != 0) {
                changes.add("%s %s → %s".formatted(field.label(), format(oldValue), format(newValue)));
            }
        }
        String prefix = after.sameValuesAs(AdaptationParameters.DEFAULTS)
                ? "Parameters restored to initial values: " : "Parameters updated: ";
        return prefix + String.join(", ", changes)
                + ". Future attempts use the new values; existing mastery is not recalculated.";
    }

    private record ParameterField(String label, Function<AdaptationParameters, BigDecimal> getter) {
    }
}
