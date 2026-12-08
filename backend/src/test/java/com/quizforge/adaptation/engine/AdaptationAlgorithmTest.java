package com.quizforge.adaptation.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quizforge.adaptation.engine.AdaptationAlgorithm.AttemptEvaluation;
import com.quizforge.adaptation.model.AdaptationParameters;
import java.math.BigDecimal;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AdaptationAlgorithmTest {

    private static final AdaptationParameters DEFAULTS = AdaptationParameters.DEFAULTS;

    private final AdaptationAlgorithm algorithm = new AdaptationAlgorithm();

    @Nested
    class AttemptScore {

        @Test
        void zeroCorrectAnswersScoreZero() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(0, 5, 0, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("0");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("0");
        }

        @Test
        void allCorrectAnswersScoreOne() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(5, 5, 5, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("1");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("1");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("1");
        }

        @Test
        void combinesAccuracyAndStreakWithConfiguredWeights() {
            // accuracy 4/5 = 0.8, streak 3/5 = 0.6 -> 0.8 * 0.8 + 0.2 * 0.6 = 0.76
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(4, 5, 3, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0.8");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("0.6");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("0.76");
        }

        @Test
        void sameAccuracyWithLongerStreakScoresHigher() {
            BigDecimal scattered = algorithm.evaluateAttempt(3, 6, 1, DEFAULTS).attemptScore();
            BigDecimal consecutive = algorithm.evaluateAttempt(3, 6, 3, DEFAULTS).attemptScore();

            assertThat(consecutive).isGreaterThan(scattered);
        }

        @Test
        void keepsSixDecimalPrecisionForRepeatingFractions() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(1, 3, 1, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0.333333");
            assertThat(evaluation.attemptScore().scale()).isEqualTo(Decimals.SCALE);
        }

        @ParameterizedTest(name = "correct={0}, total={1}, streak={2}")
        @CsvSource({"0, 0, 0", "6, 5, 5", "-1, 5, 0", "3, 5, 4", "3, 5, -1"})
        void rejectsImpossibleAttempts(int correct, int total, int streak) {
            assertThatThrownBy(() -> algorithm.evaluateAttempt(correct, total, streak, DEFAULTS))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class MasteryUpdate {

        @Test
        void appliesExponentialMovingAverageWithDefaultWeights() {
            // 0.75 * 0.5 + 0.25 * 0.76 = 0.565
            BigDecimal mastery = algorithm.updateMastery(new BigDecimal("0.5"), new BigDecimal("0.76"), DEFAULTS);

            assertThat(mastery).isEqualByComparingTo("0.565");
        }

        @Test
        void perfectAttemptFromInitialMasteryMovesHalfwayByLatestWeight() {
            BigDecimal mastery = algorithm.updateMastery(new BigDecimal("0.5"), BigDecimal.ONE, DEFAULTS);

            assertThat(mastery).isEqualByComparingTo("0.625");
        }

        @Test
        void masteryStaysWithinZeroAndOneAtTheBoundaries() {
            assertThat(algorithm.updateMastery(BigDecimal.ONE, BigDecimal.ONE, DEFAULTS)).isEqualByComparingTo("1");
            assertThat(algorithm.updateMastery(BigDecimal.ZERO, BigDecimal.ZERO, DEFAULTS)).isEqualByComparingTo("0");
        }

        @Test
        void repeatedPerfectAttemptsApproachButNeverExceedOne() {
            BigDecimal mastery = new BigDecimal("0.5");
            for (int i = 0; i < 200; i++) {
                mastery = algorithm.updateMastery(mastery, BigDecimal.ONE, DEFAULTS);
            }
            assertThat(mastery).isLessThanOrEqualTo(BigDecimal.ONE).isGreaterThan(new BigDecimal("0.999"));
        }

        @Test
        void higherLatestAttemptWeightReactsFasterToTheSameAttempt() {
            AdaptationParameters responsive = withMasteryWeights("0.4", "0.6");

            BigDecimal withDefaults = algorithm.updateMastery(new BigDecimal("0.5"), BigDecimal.ZERO, DEFAULTS);
            BigDecimal withResponsive = algorithm.updateMastery(new BigDecimal("0.5"), BigDecimal.ZERO, responsive);

            assertThat(withDefaults).isEqualByComparingTo("0.375");
            assertThat(withResponsive).isEqualByComparingTo("0.2");
        }

        @Test
        void isDeterministic() {
            BigDecimal first = algorithm.updateMastery(new BigDecimal("0.437219"), new BigDecimal("0.713333"), DEFAULTS);
            BigDecimal second = algorithm.updateMastery(new BigDecimal("0.437219"), new BigDecimal("0.713333"), DEFAULTS);

            assertThat(first).isEqualTo(second);
        }
    }

    static AdaptationParameters withMasteryWeights(String previous, String latest) {
        AdaptationParameters d = AdaptationParameters.DEFAULTS;
        return new AdaptationParameters(new BigDecimal(previous), new BigDecimal(latest), d.accuracyWeight(),
                d.streakWeight(), d.easyUpperThreshold(), d.hardLowerThreshold(), d.hysteresisMargin(),
                d.initialMastery());
    }
}
