package com.quizforge.adaptation.service;

import com.quizforge.adaptation.engine.AdaptationAlgorithm;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.shared.error.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Business rules for a parameter set. The limits keep the algorithm meaningful: both mastery components
 * must contribute, accuracy must dominate the attempt score, and every band must stay reachable.
 */
@Component
public class AdaptationParametersValidator {

    static final BigDecimal MIN_LATEST_ATTEMPT_WEIGHT = new BigDecimal("0.05");
    static final BigDecimal MAX_LATEST_ATTEMPT_WEIGHT = new BigDecimal("0.95");
    static final BigDecimal MIN_ACCURACY_WEIGHT = new BigDecimal("0.50");
    static final BigDecimal MIN_THRESHOLD = new BigDecimal("0.05");
    static final BigDecimal MAX_THRESHOLD = new BigDecimal("0.95");
    static final BigDecimal MIN_MEDIUM_BAND_WIDTH = new BigDecimal("0.10");
    static final BigDecimal MAX_HYSTERESIS_MARGIN = new BigDecimal("0.10");
    static final BigDecimal MIN_INITIAL_MASTERY = new BigDecimal("0.10");
    static final BigDecimal MAX_INITIAL_MASTERY = new BigDecimal("0.90");

    public void validate(AdaptationParameters p) {
        List<String> violations = findViolations(p);
        if (!violations.isEmpty()) {
            throw new BusinessRuleViolationException("INVALID_ADAPTATION_SETTINGS",
                    "The adaptation settings are not valid.", violations);
        }
    }

    public List<String> findViolations(AdaptationParameters p) {
        List<String> violations = new ArrayList<>();
        if (p.previousMasteryWeight().add(p.latestAttemptWeight()).compareTo(BigDecimal.ONE) != 0) {
            violations.add("Previous mastery weight and latest attempt weight must add up to 1.");
        }
        requireBetween(violations, "Latest attempt weight", p.latestAttemptWeight(), MIN_LATEST_ATTEMPT_WEIGHT,
                MAX_LATEST_ATTEMPT_WEIGHT);
        if (p.accuracyWeight().add(p.streakWeight()).compareTo(BigDecimal.ONE) != 0) {
            violations.add("Accuracy weight and streak weight must add up to 1.");
        }
        requireBetween(violations, "Accuracy weight", p.accuracyWeight(), MIN_ACCURACY_WEIGHT, BigDecimal.ONE);
        requireBetween(violations, "EASY threshold", p.easyUpperThreshold(), MIN_THRESHOLD, MAX_THRESHOLD);
        requireBetween(violations, "HARD threshold", p.hardLowerThreshold(), MIN_THRESHOLD, MAX_THRESHOLD);
        BigDecimal mediumBandWidth = p.hardLowerThreshold().subtract(p.easyUpperThreshold());
        if (mediumBandWidth.compareTo(MIN_MEDIUM_BAND_WIDTH) < 0) {
            violations.add("The HARD threshold must be at least " + MIN_MEDIUM_BAND_WIDTH.toPlainString()
                    + " above the EASY threshold.");
        }
        requireBetween(violations, "Hysteresis margin", p.hysteresisMargin(), BigDecimal.ZERO, MAX_HYSTERESIS_MARGIN);
        if (p.hysteresisMargin().multiply(BigDecimal.TWO).compareTo(mediumBandWidth) >= 0) {
            violations.add("The hysteresis margin must be less than half the width of the MEDIUM band.");
        }
        requireReachable(violations, "EASY", p.easyUpperThreshold(), p.hysteresisMargin(), Difficulty.EASY);
        requireReachable(violations, "HARD", p.hardLowerThreshold(), p.hysteresisMargin(), Difficulty.MEDIUM);
        requireBetween(violations, "Initial mastery", p.initialMastery(), MIN_INITIAL_MASTERY, MAX_INITIAL_MASTERY);
        return violations;
    }

    /**
     * Mastery from quizzes at one level converges to that level's difficulty credit and never passes it. A learner
     * follows the recommended difficulty, so leaving a level must need less mastery than its own quizzes can show:
     * otherwise, for example, an EASY threshold of 0.74 with a 0.10 margin needs 0.84, EASY quizzes stop at 0.65,
     * and the learner stays on EASY forever however well they answer.
     */
    private static void requireReachable(List<String> violations, String threshold, BigDecimal value,
            BigDecimal margin, Difficulty levelBelow) {
        BigDecimal ceiling = AdaptationAlgorithm.difficultyCredit(levelBelow);
        if (value.add(margin).compareTo(ceiling) >= 0) {
            violations.add(("The %s threshold plus the hysteresis margin must be below %s, the highest mastery "
                    + "%s quizzes can reach.").formatted(threshold, ceiling.toPlainString(), levelBelow));
        }
    }

    private static void requireBetween(List<String> violations, String label, BigDecimal value, BigDecimal min,
            BigDecimal max) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            violations.add("%s must be between %s and %s.".formatted(label, min.toPlainString(), max.toPlainString()));
        }
    }
}
