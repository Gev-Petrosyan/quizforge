package com.quizforge.adaptation.engine;

import static com.quizforge.shared.domain.Difficulty.EASY;
import static com.quizforge.shared.domain.Difficulty.HARD;
import static com.quizforge.shared.domain.Difficulty.MEDIUM;
import static org.assertj.core.api.Assertions.assertThat;

import com.quizforge.adaptation.engine.DifficultyPolicy.DifficultySelection;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.DifficultyDecision;
import com.quizforge.shared.domain.Difficulty;
import java.math.BigDecimal;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DifficultySelectionTest {

    private static final AdaptationParameters DEFAULTS = AdaptationParameters.DEFAULTS;

    private final DifficultyPolicy policy = new DifficultyPolicy();

    @ParameterizedTest(name = "mastery {0} -> {1}")
    @CsvSource({
            "0.000000, EASY",
            "0.399999, EASY",
            "0.400000, MEDIUM",
            "0.750000, MEDIUM",
            "0.750001, HARD",
            "1.000000, HARD"})
    void bandsFollowTheSpecifiedThresholds(String mastery, Difficulty expected) {
        assertThat(policy.bandFor(new BigDecimal(mastery), DEFAULTS)).isEqualTo(expected);
    }

    @Test
    void initialDifficultyIsMediumForTheInitialMastery() {
        assertThat(policy.initialDifficulty(DEFAULTS)).isEqualTo(MEDIUM);
    }

    @Nested
    class Hysteresis {

        @Test
        void singlePoorAttemptJustBelowTheThresholdDoesNotDropDifficulty() {
            // One attempt scoring 0 from the initial 0.50 gives 0.375: below 0.40 but within the 0.03 margin.
            DifficultySelection selection = policy.select(MEDIUM, new BigDecimal("0.375"), DEFAULTS);

            assertThat(selection.band()).isEqualTo(EASY);
            assertThat(selection.newDifficulty()).isEqualTo(MEDIUM);
            assertThat(selection.decision()).isEqualTo(DifficultyDecision.HELD_BY_MARGIN);
            assertThat(selection.explanation()).contains("0.375", "0.40", "0.03", "stays MEDIUM");
        }

        @Test
        void decreasesOnceMasteryClearsTheLowerMargin() {
            DifficultySelection selection = policy.select(MEDIUM, new BigDecimal("0.37"), DEFAULTS);

            assertThat(selection.newDifficulty()).isEqualTo(EASY);
            assertThat(selection.decision()).isEqualTo(DifficultyDecision.DECREASED);
        }

        @Test
        void increaseRequiresMasteryAtLeastThresholdPlusMargin() {
            assertThat(policy.select(MEDIUM, new BigDecimal("0.779999"), DEFAULTS).newDifficulty()).isEqualTo(MEDIUM);
            assertThat(policy.select(MEDIUM, new BigDecimal("0.78"), DEFAULTS).newDifficulty()).isEqualTo(HARD);
        }

        @Test
        void recoveringFromEasyAlsoRequiresTheMargin() {
            assertThat(policy.select(EASY, new BigDecimal("0.42"), DEFAULTS).decision())
                    .isEqualTo(DifficultyDecision.HELD_BY_MARGIN);
            assertThat(policy.select(EASY, new BigDecimal("0.43"), DEFAULTS).decision())
                    .isEqualTo(DifficultyDecision.INCREASED);
        }

        @Test
        void zeroMarginSwitchesExactlyAtTheThreshold() {
            AdaptationParameters noMargin = new AdaptationParameters(DEFAULTS.previousMasteryWeight(),
                    DEFAULTS.latestAttemptWeight(), DEFAULTS.accuracyWeight(), DEFAULTS.streakWeight(),
                    DEFAULTS.easyUpperThreshold(), DEFAULTS.hardLowerThreshold(), BigDecimal.ZERO,
                    DEFAULTS.initialMastery());

            assertThat(policy.select(MEDIUM, new BigDecimal("0.399999"), noMargin).newDifficulty()).isEqualTo(EASY);
            assertThat(policy.select(EASY, new BigDecimal("0.40"), noMargin).newDifficulty()).isEqualTo(MEDIUM);
        }
    }

    @Nested
    class OneStepAtATime {

        @Test
        void easyNeverJumpsStraightToHard() {
            DifficultySelection selection = policy.select(EASY, new BigDecimal("0.95"), DEFAULTS);

            assertThat(selection.band()).isEqualTo(HARD);
            assertThat(selection.newDifficulty()).isEqualTo(MEDIUM);
            assertThat(selection.decision()).isEqualTo(DifficultyDecision.STEP_LIMITED);
        }

        @Test
        void hardNeverDropsStraightToEasy() {
            DifficultySelection selection = policy.select(HARD, new BigDecimal("0.05"), DEFAULTS);

            assertThat(selection.newDifficulty()).isEqualTo(MEDIUM);
            assertThat(selection.decision()).isEqualTo(DifficultyDecision.STEP_LIMITED);
        }
    }

    @Test
    void unchangedInsideTheCurrentBandExplainsTheBand() {
        DifficultySelection selection = policy.select(MEDIUM, new BigDecimal("0.565"), DEFAULTS);

        assertThat(selection.decision()).isEqualTo(DifficultyDecision.UNCHANGED);
        assertThat(selection.explanation()).contains("[0.40, 0.75]");
    }
}
