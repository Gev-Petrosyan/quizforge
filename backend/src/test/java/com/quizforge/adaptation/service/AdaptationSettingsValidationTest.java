package com.quizforge.adaptation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.shared.error.BusinessRuleViolationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AdaptationSettingsValidationTest {

    private final AdaptationParametersValidator validator = new AdaptationParametersValidator();

    @Test
    void defaultsAreValid() {
        assertThat(validator.findViolations(AdaptationParameters.DEFAULTS)).isEmpty();
    }

    @Test
    void masteryWeightsMustSumToOne() {
        assertThat(validator.findViolations(params("0.70", "0.40", "0.8", "0.2", "0.40", "0.75", "0.03", "0.5")))
                .contains("Previous mastery weight and latest attempt weight must add up to 1.");
    }

    @Test
    void latestAttemptWeightCannotSilenceEitherComponent() {
        assertThat(validator.findViolations(params("1.00", "0.00", "0.8", "0.2", "0.40", "0.75", "0.03", "0.5")))
                .contains("Latest attempt weight must be between 0.05 and 0.95.");
        assertThat(validator.findViolations(params("0.00", "1.00", "0.8", "0.2", "0.40", "0.75", "0.03", "0.5")))
                .contains("Latest attempt weight must be between 0.05 and 0.95.");
    }

    @Test
    void accuracyMustDominateTheAttemptScore() {
        assertThat(validator.findViolations(params("0.75", "0.25", "0.3", "0.7", "0.40", "0.75", "0.03", "0.5")))
                .contains("Accuracy weight must be between 0.50 and 1.");
    }

    @Test
    void thresholdsMustLeaveAReachableMediumBand() {
        assertThat(validator.findViolations(params("0.75", "0.25", "0.8", "0.2", "0.70", "0.75", "0.03", "0.5")))
                .contains("The HARD threshold must be at least 0.10 above the EASY threshold.");
        assertThat(validator.findViolations(params("0.75", "0.25", "0.8", "0.2", "0.40", "0.52", "0.08", "0.5")))
                .contains("The hysteresis margin must be less than half the width of the MEDIUM band.");
    }

    @Test
    void eachBandMustBeReachableWithTheQuizzesOfTheLevelBelow() {
        // 0.74 + 0.10 = 0.84 is above what EASY quizzes can show (0.65): the learner would stay on EASY forever.
        assertThat(validator.findViolations(params("0.05", "0.95", "1", "0", "0.74", "0.95", "0.10", "0.9")))
                .contains("The EASY threshold plus the hysteresis margin must be below 0.65, the highest mastery "
                        + "EASY quizzes can reach.",
                        "The HARD threshold plus the hysteresis margin must be below 0.90, the highest mastery "
                                + "MEDIUM quizzes can reach.");
        assertThat(validator.findViolations(params("0.75", "0.25", "0.8", "0.2", "0.60", "0.85", "0.04", "0.5")))
                .as("0.64 and 0.89 are just below the ceilings").isEmpty();
        assertThat(validator.findViolations(params("0.75", "0.25", "0.8", "0.2", "0.60", "0.85", "0.05", "0.5")))
                .as("0.65 equals the EASY ceiling, which mastery never passes").hasSize(2);
    }

    @Test
    void throwsWithEveryViolation() {
        AdaptationParameters invalid = params("0.9", "0.9", "0.1", "0.1", "0.9", "0.1", "0.5", "0.99");

        assertThatThrownBy(() -> validator.validate(invalid))
                .isInstanceOfSatisfying(BusinessRuleViolationException.class, ex -> {
                    assertThat(ex.code()).isEqualTo("INVALID_ADAPTATION_SETTINGS");
                    assertThat(ex.violations()).hasSizeGreaterThanOrEqualTo(6);
                });
    }

    @Test
    void describesChangedParametersForTheHistory() {
        String description = AdaptationSettingsService.describeChanges(AdaptationParameters.DEFAULTS,
                params("0.60", "0.40", "0.8", "0.2", "0.40", "0.75", "0.03", "0.5"));

        assertThat(description).isEqualTo("Parameters updated: previous mastery weight 0.75 → 0.60, "
                + "latest attempt weight 0.25 → 0.40. Future attempts use the new values; existing mastery is not "
                + "recalculated.");
    }

    private static AdaptationParameters params(String previous, String latest, String accuracy, String streak,
            String easy, String hard, String margin, String initial) {
        return new AdaptationParameters(new BigDecimal(previous), new BigDecimal(latest), new BigDecimal(accuracy),
                new BigDecimal(streak), new BigDecimal(easy), new BigDecimal(hard), new BigDecimal(margin),
                new BigDecimal(initial));
    }
}
