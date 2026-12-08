package com.quizforge.adaptation.engine;

import static com.quizforge.adaptation.engine.Decimals.format;

import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.DifficultyDecision;
import com.quizforge.shared.domain.Difficulty;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Chooses the next difficulty from mastery.
 *
 * <p>Bands: mastery below {@code easyUpperThreshold} is EASY, above {@code hardLowerThreshold} is HARD,
 * anything in between (inclusive) is MEDIUM. Two safeguards keep a single unusual attempt from causing
 * instability:
 * <ol>
 *     <li><b>Hysteresis</b> - to leave the current difficulty, mastery must pass the threshold by at least
 *     {@code hysteresisMargin}. Without it, mastery hovering around 0.40 would flip EASY/MEDIUM every quiz.</li>
 *     <li><b>One step at a time</b> - difficulty moves at most one level per attempt, so EASY never jumps
 *     straight to HARD.</li>
 * </ol>
 */
@Component
public class DifficultyPolicy {

    public Difficulty bandFor(BigDecimal mastery, AdaptationParameters parameters) {
        if (mastery.compareTo(parameters.easyUpperThreshold()) < 0) {
            return Difficulty.EASY;
        }
        if (mastery.compareTo(parameters.hardLowerThreshold()) > 0) {
            return Difficulty.HARD;
        }
        return Difficulty.MEDIUM;
    }

    /** Difficulty of a topic that has not been practiced: the band of the initial mastery (MEDIUM by default). */
    public Difficulty initialDifficulty(AdaptationParameters parameters) {
        return bandFor(parameters.initialMastery(), parameters);
    }

    public DifficultySelection select(Difficulty current, BigDecimal mastery, AdaptationParameters parameters) {
        Difficulty band = bandFor(mastery, parameters);
        if (band == current) {
            return new DifficultySelection(band, current, DifficultyDecision.UNCHANGED,
                    "Mastery %s is within the %s band %s, so difficulty stays %s."
                            .formatted(format(mastery), current, bandRange(current, parameters), current));
        }
        boolean harder = band.isHarderThan(current);
        Difficulty next = harder ? current.harder() : current.easier();
        BigDecimal threshold = thresholdBetween(current, next, parameters);
        BigDecimal margin = parameters.hysteresisMargin();
        BigDecimal requiredMastery = harder ? threshold.add(margin) : threshold.subtract(margin);
        boolean marginCleared = harder ? mastery.compareTo(requiredMastery) >= 0
                : mastery.compareTo(requiredMastery) <= 0;

        if (!marginCleared) {
            return new DifficultySelection(band, current, DifficultyDecision.HELD_BY_MARGIN,
                    ("Mastery %s crossed the %s threshold %s but not by the %s margin (needs %s %s), "
                            + "so difficulty stays %s to avoid flip-flopping.")
                            .formatted(format(mastery), harder ? "upper" : "lower", format(threshold),
                                    format(margin), harder ? "at least" : "at most", format(requiredMastery),
                                    current));
        }
        String direction = harder ? "increases" : "decreases";
        if (next != band) {
            return new DifficultySelection(band, next, DifficultyDecision.STEP_LIMITED,
                    "Mastery %s points to %s, but difficulty changes one level at a time, so it %s from %s to %s."
                            .formatted(format(mastery), band, direction, current, next));
        }
        return new DifficultySelection(band, next, harder ? DifficultyDecision.INCREASED : DifficultyDecision.DECREASED,
                "Mastery %s cleared the %s threshold %s by the %s margin, so difficulty %s from %s to %s."
                        .formatted(format(mastery), harder ? "upper" : "lower", format(threshold), format(margin),
                                direction, current, next));
    }

    private static BigDecimal thresholdBetween(Difficulty a, Difficulty b, AdaptationParameters parameters) {
        boolean involvesEasy = a == Difficulty.EASY || b == Difficulty.EASY;
        return involvesEasy ? parameters.easyUpperThreshold() : parameters.hardLowerThreshold();
    }

    private static String bandRange(Difficulty difficulty, AdaptationParameters parameters) {
        String easy = format(parameters.easyUpperThreshold());
        String hard = format(parameters.hardLowerThreshold());
        return switch (difficulty) {
            case EASY -> "[0.00, " + easy + ")";
            case MEDIUM -> "[" + easy + ", " + hard + "]";
            case HARD -> "(" + hard + ", 1.00]";
        };
    }

    /**
     * @param band          the difficulty mastery points to, before safeguards
     * @param newDifficulty the difficulty actually selected
     */
    public record DifficultySelection(Difficulty band, Difficulty newDifficulty, DifficultyDecision decision,
            String explanation) {
    }
}
