package com.quizforge.adaptation.dto;

import com.quizforge.adaptation.model.AdaptationEventType;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.DifficultyDecision;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.topic.dto.TopicRef;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;

public final class AdaptationDtos {

    private AdaptationDtos() {
    }

    public record ParametersDto(BigDecimal previousMasteryWeight, BigDecimal latestAttemptWeight,
            BigDecimal accuracyWeight, BigDecimal streakWeight, BigDecimal easyUpperThreshold,
            BigDecimal hardLowerThreshold, BigDecimal hysteresisMargin, BigDecimal initialMastery) {

        public static ParametersDto from(AdaptationParameters parameters) {
            return new ParametersDto(parameters.previousMasteryWeight(), parameters.latestAttemptWeight(),
                    parameters.accuracyWeight(), parameters.streakWeight(), parameters.easyUpperThreshold(),
                    parameters.hardLowerThreshold(), parameters.hysteresisMargin(), parameters.initialMastery());
        }
    }

    /** Shape checks only; relationships between values are checked by AdaptationParametersValidator. */
    public record UpdateSettingsRequest(
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal previousMasteryWeight,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal latestAttemptWeight,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal accuracyWeight,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal streakWeight,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal easyUpperThreshold,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal hardLowerThreshold,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal hysteresisMargin,
            @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal initialMastery) {

        public AdaptationParameters toParameters() {
            return new AdaptationParameters(previousMasteryWeight, latestAttemptWeight, accuracyWeight, streakWeight,
                    easyUpperThreshold, hardLowerThreshold, hysteresisMargin, initialMastery);
        }
    }

    public record AdaptationOverviewResponse(ParametersDto parameters, ParametersDto defaults,
            Difficulty initialDifficulty, int epoch, Instant lastResetAt, Instant updatedAt) {
    }

    /**
     * @param band the difficulty the current mastery points to before safeguards; may differ from
     *             {@code currentDifficulty} while hysteresis holds it
     */
    public record TopicMasteryView(TopicRef topic, String category, BigDecimal mastery, Difficulty currentDifficulty,
            Difficulty band, int attemptsCount, Instant lastAttemptAt, boolean practiced) {
    }

    /**
     * @param performanceScore null (as are quizDifficulty and difficultyCredit) for attempts recorded before the
     *                         difficulty credit existed; their attemptScore is the uncredited performance
     */
    public record AdaptationEventView(long id, AdaptationEventType type, int epoch, TopicRef topic, Long attemptId,
            BigDecimal previousMastery, BigDecimal newMastery, BigDecimal accuracy, BigDecimal streakScore,
            BigDecimal performanceScore, Difficulty quizDifficulty, BigDecimal difficultyCredit,
            BigDecimal attemptScore, Difficulty previousDifficulty, Difficulty newDifficulty,
            DifficultyDecision decision, String reason, ParametersDto parameters, Instant createdAt) {
    }

    /**
     * What one completed attempt changed. Returned with the attempt result.
     *
     * @param performanceScore null (as are quizDifficulty and difficultyCredit) for attempts recorded before the
     *                         difficulty credit existed
     * @param attemptScore     performanceScore × difficultyCredit: the value that entered the mastery update
     */
    public record AdaptationChange(BigDecimal accuracy, BigDecimal streakScore, BigDecimal performanceScore,
            Difficulty quizDifficulty, BigDecimal difficultyCredit, BigDecimal attemptScore,
            BigDecimal previousMastery, BigDecimal newMastery, Difficulty previousDifficulty,
            Difficulty newDifficulty, DifficultyDecision decision, String reason, ParametersDto parameters) {
    }

    public record ResetResponse(int topicsReset, int epoch, ParametersDto parameters, String message) {
    }

    /** @param mastery null when the topic has not been practiced */
    public record Recommendation(TopicRef topic, Difficulty difficulty, BigDecimal mastery, String reason) {
    }
}
