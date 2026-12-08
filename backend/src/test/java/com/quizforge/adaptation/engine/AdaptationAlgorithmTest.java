package com.quizforge.adaptation.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.quizforge.shared.domain.Difficulty.EASY;
import static com.quizforge.shared.domain.Difficulty.HARD;
import static com.quizforge.shared.domain.Difficulty.MEDIUM;

import com.quizforge.adaptation.engine.AdaptationAlgorithm.AttemptEvaluation;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.shared.domain.Difficulty;
import java.math.BigDecimal;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AdaptationAlgorithmTest {

    private static final AdaptationParameters DEFAULTS = AdaptationParameters.DEFAULTS;

    private final AdaptationAlgorithm algorithm = new AdaptationAlgorithm();

    @Nested
    /** HARD quizzes get full credit, so here the attempt score equals the performance score. */
    class AttemptScore {

        @Test
        void zeroCorrectAnswersScoreZero() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(0, 5, 0, HARD, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("0");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("0");
        }

        @Test
        void allCorrectAnswersScoreOne() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(5, 5, 5, HARD, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("1");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("1");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("1");
        }

        @Test
        void combinesAccuracyAndStreakWithConfiguredWeights() {
            // accuracy 4/5 = 0.8, streak 3/5 = 0.6 -> 0.8 * 0.8 + 0.2 * 0.6 = 0.76
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(4, 5, 3, HARD, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0.8");
            assertThat(evaluation.streakScore()).isEqualByComparingTo("0.6");
            assertThat(evaluation.attemptScore()).isEqualByComparingTo("0.76");
        }

        @Test
        void sameAccuracyWithLongerStreakScoresHigher() {
            BigDecimal scattered = algorithm.evaluateAttempt(3, 6, 1, HARD, DEFAULTS).attemptScore();
            BigDecimal consecutive = algorithm.evaluateAttempt(3, 6, 3, HARD, DEFAULTS).attemptScore();

            assertThat(consecutive).isGreaterThan(scattered);
        }

        @Test
        void keepsSixDecimalPrecisionForRepeatingFractions() {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(1, 3, 1, HARD, DEFAULTS);

            assertThat(evaluation.accuracy()).isEqualByComparingTo("0.333333");
            assertThat(evaluation.attemptScore().scale()).isEqualTo(Decimals.SCALE);
        }

        @ParameterizedTest(name = "correct={0}, total={1}, streak={2}")
        @CsvSource({"0, 0, 0", "6, 5, 5", "-1, 5, 0", "3, 5, 4", "3, 5, -1"})
        void rejectsImpossibleAttempts(int correct, int total, int streak) {
            assertThatThrownBy(() -> algorithm.evaluateAttempt(correct, total, streak, HARD, DEFAULTS))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class DifficultyCredit {

        @ParameterizedTest(name = "{0} quiz -> credit {1}, attempt score {2}")
        @CsvSource({"EASY, 0.65, 0.494", "MEDIUM, 0.90, 0.684", "HARD, 1.00, 0.76"})
        void scalesPerformanceByQuizDifficulty(Difficulty difficulty, String credit, String attemptScore) {
            AttemptEvaluation evaluation = algorithm.evaluateAttempt(4, 5, 3, difficulty, DEFAULTS);

            assertThat(evaluation.performanceScore()).isEqualByComparingTo("0.76");
            assertThat(evaluation.quizDifficulty()).isEqualTo(difficulty);
            assertThat(evaluation.difficultyCredit()).isEqualByComparingTo(credit);
            assertThat(evaluation.attemptScore()).isEqualByComparingTo(attemptScore);
        }

        @Test
        void creditGrowsWithDifficulty() {
            assertThat(AdaptationAlgorithm.difficultyCredit(EASY))
                    .isLessThan(AdaptationAlgorithm.difficultyCredit(MEDIUM));
            assertThat(AdaptationAlgorithm.difficultyCredit(MEDIUM))
                    .isLessThan(AdaptationAlgorithm.difficultyCredit(HARD));
            assertThat(AdaptationAlgorithm.difficultyCredit(HARD)).isEqualByComparingTo("1");
        }

        /** The exploit the credit closes: repeating perfect EASY quizzes used to lead to HARD in three attempts. */
        @Test
        void perfectEasyQuizzesAloneNeverReachHard() {
            DifficultyPolicy policy = new DifficultyPolicy();
            BigDecimal mastery = DEFAULTS.initialMastery();
            Difficulty difficulty = policy.initialDifficulty(DEFAULTS);
            for (int i = 0; i < 100; i++) {
                BigDecimal score = algorithm.evaluateAttempt(5, 5, 5, EASY, DEFAULTS).attemptScore();
                mastery = algorithm.updateMastery(mastery, score, DEFAULTS);
                difficulty = policy.select(difficulty, mastery, DEFAULTS).newDifficulty();
            }
            assertThat(mastery).isLessThanOrEqualTo(new BigDecimal("0.65"));
            assertThat(difficulty).isEqualTo(MEDIUM);
        }

        @Test
        void perfectMediumQuizzesDoReachHard() {
            DifficultyPolicy policy = new DifficultyPolicy();
            BigDecimal mastery = DEFAULTS.initialMastery();
            Difficulty difficulty = MEDIUM;
            for (int i = 0; i < 10 && difficulty == MEDIUM; i++) {
                BigDecimal score = algorithm.evaluateAttempt(5, 5, 5, MEDIUM, DEFAULTS).attemptScore();
                mastery = algorithm.updateMastery(mastery, score, DEFAULTS);
                difficulty = policy.select(difficulty, mastery, DEFAULTS).newDifficulty();
            }
            assertThat(difficulty).isEqualTo(HARD);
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
