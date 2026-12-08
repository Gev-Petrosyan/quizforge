package com.quizforge.attempt.controller;

import com.quizforge.attempt.dto.AttemptDtos.AttemptDetailResponse;
import com.quizforge.attempt.dto.AttemptDtos.AttemptSummary;
import com.quizforge.attempt.dto.AttemptDtos.StartAttemptRequest;
import com.quizforge.attempt.dto.AttemptDtos.SubmitAttemptRequest;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.service.AttemptService;
import com.quizforge.profile.web.CurrentProfile;
import com.quizforge.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/attempts")
@Tag(name = "Attempts")
public class AttemptController {

    private final AttemptService attemptService;

    public AttemptController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @PostMapping
    @Operation(summary = "Start (or resume) the attempt on a quiz", description = """
            A quiz has one attempt: an IN_PROGRESS attempt is returned again, and a completed quiz gives \
            409 QUIZ_ALREADY_COMPLETED, since its results reveal the answers. Generate a new quiz to practise \
            again.""")
    public ResponseEntity<AttemptDetailResponse> start(CurrentProfile profile,
            @Valid @RequestBody StartAttemptRequest request) {
        AttemptDetailResponse attempt = attemptService.start(profile.id(), request.quizId());
        return ResponseEntity.created(URI.create("/api/attempts/" + attempt.id())).body(attempt);
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit answers; scores the attempt and updates adaptation",
            description = "Returns 409 if the attempt was already submitted and 422 for answers outside the quiz.")
    public AttemptDetailResponse submit(CurrentProfile profile, @PathVariable long id,
            @Valid @RequestBody SubmitAttemptRequest request) {
        return attemptService.submit(profile.id(), id, request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "An attempt; answers and explanations are included only once it is completed")
    public AttemptDetailResponse get(CurrentProfile profile, @PathVariable long id) {
        return attemptService.get(profile.id(), id);
    }

    @GetMapping
    @Operation(summary = "Attempt history, most recent first")
    public PageResponse<AttemptSummary> list(CurrentProfile profile,
            @RequestParam(required = false) AttemptStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return attemptService.list(profile.id(), status, PageRequest.of(page, size));
    }
}
