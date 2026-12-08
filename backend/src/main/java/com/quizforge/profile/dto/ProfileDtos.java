package com.quizforge.profile.dto;

import com.quizforge.shared.domain.QuizLimits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record ProfileResponse(long id, String username, String displayName, int preferredQuestionCount,
            boolean timerEnabled) {
    }

    /** Sign-in data handed to the auth module; never returned by the API. */
    public record ProfileCredentials(long profileId, String passwordHash) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 80) String displayName,
            @NotNull @Min(QuizLimits.MIN_QUESTIONS) @Max(QuizLimits.MAX_QUESTIONS) Integer preferredQuestionCount,
            @NotNull Boolean timerEnabled) {
    }
}
