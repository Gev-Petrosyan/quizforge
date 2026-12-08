package com.quizforge.adaptation.model;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/**
 * The complete, persisted parameter set of the adaptation algorithm. Embedded both in the live settings
 * and in every adaptation event, so each historical decision records exactly which parameters produced it.
 *
 * @param previousMasteryWeight weight of the old mastery in the mastery update
 * @param latestAttemptWeight   weight of the latest attempt score in the mastery update
 * @param accuracyWeight        weight of accuracy in the attempt score
 * @param streakWeight          weight of the normalized longest correct streak in the attempt score
 * @param easyUpperThreshold    mastery below this selects EASY
 * @param hardLowerThreshold    mastery above this selects HARD
 * @param hysteresisMargin      how far past a threshold mastery must move before difficulty changes
 * @param initialMastery        mastery of a topic that has not been practiced (or was reset)
 */
@Embeddable
public record AdaptationParameters(
        BigDecimal previousMasteryWeight,
        BigDecimal latestAttemptWeight,
        BigDecimal accuracyWeight,
        BigDecimal streakWeight,
        BigDecimal easyUpperThreshold,
        BigDecimal hardLowerThreshold,
        BigDecimal hysteresisMargin,
        BigDecimal initialMastery) {

    /** Initial parameters from the specification. Also the target of "restore defaults" and of a reset. */
    public static final AdaptationParameters DEFAULTS = new AdaptationParameters(
            new BigDecimal("0.7500"),
            new BigDecimal("0.2500"),
            new BigDecimal("0.8000"),
            new BigDecimal("0.2000"),
            new BigDecimal("0.4000"),
            new BigDecimal("0.7500"),
            new BigDecimal("0.0300"),
            new BigDecimal("0.5000"));

    /** Numeric equality, ignoring scale differences such as 0.25 versus 0.2500. */
    public boolean sameValuesAs(AdaptationParameters other) {
        return previousMasteryWeight.compareTo(other.previousMasteryWeight) == 0
                && latestAttemptWeight.compareTo(other.latestAttemptWeight) == 0
                && accuracyWeight.compareTo(other.accuracyWeight) == 0
                && streakWeight.compareTo(other.streakWeight) == 0
                && easyUpperThreshold.compareTo(other.easyUpperThreshold) == 0
                && hardLowerThreshold.compareTo(other.hardLowerThreshold) == 0
                && hysteresisMargin.compareTo(other.hysteresisMargin) == 0
                && initialMastery.compareTo(other.initialMastery) == 0;
    }
}
