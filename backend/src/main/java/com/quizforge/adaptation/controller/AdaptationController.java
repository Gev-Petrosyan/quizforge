package com.quizforge.adaptation.controller;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationEventView;
import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationOverviewResponse;
import com.quizforge.adaptation.dto.AdaptationDtos.ResetResponse;
import com.quizforge.adaptation.dto.AdaptationDtos.TopicMasteryView;
import com.quizforge.adaptation.dto.AdaptationDtos.UpdateSettingsRequest;
import com.quizforge.adaptation.service.AdaptationResetService;
import com.quizforge.adaptation.service.AdaptationService;
import com.quizforge.adaptation.service.AdaptationSettingsService;
import com.quizforge.profile.web.CurrentProfile;
import com.quizforge.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/adaptation")
@Tag(name = "Adaptation")
public class AdaptationController {

    private final AdaptationSettingsService settingsService;
    private final AdaptationService adaptationService;
    private final AdaptationResetService resetService;

    public AdaptationController(AdaptationSettingsService settingsService, AdaptationService adaptationService,
            AdaptationResetService resetService) {
        this.settingsService = settingsService;
        this.adaptationService = adaptationService;
        this.resetService = resetService;
    }

    @GetMapping
    @Operation(summary = "Current and initial adaptation parameters, epoch and last reset")
    public AdaptationOverviewResponse getOverview(CurrentProfile profile) {
        return settingsService.getOverview(profile.id());
    }

    @GetMapping("/topics")
    @Operation(summary = "Mastery and adaptive difficulty for every topic")
    public List<TopicMasteryView> getTopicMasteries(CurrentProfile profile) {
        return adaptationService.getTopicMasteries(profile.id());
    }

    @GetMapping("/events")
    @Operation(summary = "Adaptation history, newest first",
            description = "Every event explains a change and records the parameters that produced it.")
    public PageResponse<AdaptationEventView> getEvents(CurrentProfile profile,
            @RequestParam(required = false) Long topicId,
            @RequestParam(defaultValue = "false") boolean currentEpochOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return adaptationService.getEvents(profile.id(), topicId, currentEpochOnly, PageRequest.of(page, size));
    }

    @PutMapping("/settings")
    @Operation(summary = "Change adaptation parameters",
            description = "Applies to future attempts only; existing mastery is not recalculated.")
    public AdaptationOverviewResponse updateSettings(CurrentProfile profile,
            @Valid @RequestBody UpdateSettingsRequest request) {
        return settingsService.updateParameters(profile.id(), request.toParameters());
    }

    @PostMapping("/settings/restore-defaults")
    @Operation(summary = "Restore the initial parameters without touching mastery")
    public AdaptationOverviewResponse restoreDefaults(CurrentProfile profile) {
        return settingsService.restoreDefaults(profile.id());
    }

    @PostMapping("/reset")
    @Operation(summary = "Reset adaptation to its initial state",
            description = "Restores parameters, clears topic mastery and starts a new epoch. Attempts are kept.")
    public ResetResponse reset(CurrentProfile profile) {
        return resetService.reset(profile.id());
    }
}
