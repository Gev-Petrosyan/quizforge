package com.quizforge.adaptation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quizforge.adaptation.dto.AdaptationDtos.ResetResponse;
import com.quizforge.adaptation.engine.DifficultyPolicy;
import com.quizforge.adaptation.model.AdaptationEvent;
import com.quizforge.adaptation.model.AdaptationEventType;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.AdaptationSettings;
import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdaptationResetTest {

    private static final long PROFILE = 5L;
    private static final Instant NOW = Instant.parse("2026-12-02T09:30:00Z");

    @Mock
    private AdaptationSettingsService settingsService;
    @Mock
    private TopicMasteryRepository masteryRepository;
    @Mock
    private AdaptationEventRepository eventRepository;

    private AdaptationResetService resetService;
    private AdaptationSettings settings;

    @BeforeEach
    void setUp() {
        resetService = new AdaptationResetService(settingsService, masteryRepository, eventRepository,
                new DifficultyPolicy(), Clock.fixed(NOW, ZoneOffset.UTC));
        settings = new AdaptationSettings(PROFILE, NOW.minusSeconds(3600));
        settings.changeParameters(new AdaptationParameters(new BigDecimal("0.5"), new BigDecimal("0.5"),
                new BigDecimal("0.9"), new BigDecimal("0.1"), new BigDecimal("0.3"), new BigDecimal("0.8"),
                new BigDecimal("0.05"), new BigDecimal("0.6")), NOW.minusSeconds(60));
        when(settingsService.lockSettings(PROFILE)).thenReturn(settings);
    }

    @Test
    void restoresInitialParametersClearsMasteryAndStartsANewEpoch() {
        when(masteryRepository.deleteAllByProfileId(PROFILE)).thenReturn(3);

        ResetResponse response = resetService.reset(PROFILE);

        verify(masteryRepository).deleteAllByProfileId(PROFILE);
        assertThat(settings.getParameters()).isEqualTo(AdaptationParameters.DEFAULTS);
        assertThat(settings.getEpoch()).isEqualTo(2);
        assertThat(settings.getLastResetAt()).isEqualTo(NOW);
        assertThat(response.topicsReset()).isEqualTo(3);
        assertThat(response.epoch()).isEqualTo(2);
    }

    @Test
    void recordsAResetEventThatExplainsWhatWasAndWasNotReset() {
        when(masteryRepository.deleteAllByProfileId(PROFILE)).thenReturn(3);

        ResetResponse response = resetService.reset(PROFILE);

        ArgumentCaptor<AdaptationEvent> captor = ArgumentCaptor.forClass(AdaptationEvent.class);
        verify(eventRepository).save(captor.capture());
        AdaptationEvent event = captor.getValue();
        assertThat(event.getType()).isEqualTo(AdaptationEventType.RESET);
        assertThat(event.getEpoch()).isEqualTo(2);
        assertThat(event.getParameters()).isEqualTo(AdaptationParameters.DEFAULTS);
        assertThat(event.getReason())
                .isEqualTo(response.message())
                .contains("3 topics", "0.50 mastery", "MEDIUM difficulty", "attempts", "kept", "epoch 1");
    }

    @Test
    void repeatedResetsKeepIncrementingTheEpoch() {
        resetService.reset(PROFILE);
        ResetResponse second = resetService.reset(PROFILE);

        assertThat(second.epoch()).isEqualTo(3);
        assertThat(second.topicsReset()).isZero();
        assertThat(second.message()).contains("0 topics");
    }
}
