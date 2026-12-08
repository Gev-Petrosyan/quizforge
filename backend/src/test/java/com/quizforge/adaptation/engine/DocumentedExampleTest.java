package com.quizforge.adaptation.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.quizforge.adaptation.engine.AdaptationAlgorithm.AttemptEvaluation;
import com.quizforge.adaptation.engine.DifficultyPolicy.DifficultySelection;
import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.adaptation.model.DifficultyDecision;
import com.quizforge.shared.domain.Difficulty;
import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The worked example in docs/adaptation-algorithm.md, executed step by step. If the engine changes,
 * this test fails and the documentation must be updated with it.
 *
 * <p>The learner follows the recommendation, so every quiz is taken at the topic's current difficulty.
 */
class DocumentedExampleTest {

    private final AdaptationAlgorithm algorithm = new AdaptationAlgorithm();
    private final DifficultyPolicy policy = new DifficultyPolicy();

    @ParameterizedTest(name = "step {0}")
    @CsvSource({
            // step, correct, total, streak, mastery before, difficulty before (= quiz difficulty),
            // performance, credit, attempt score, mastery after, difficulty after, decision
            "1, 4, 5, 3, 0.500000, MEDIUM, 0.76, 0.90, 0.684, 0.546000, MEDIUM, UNCHANGED",
            "2, 5, 5, 5, 0.546000, MEDIUM, 1.00, 0.90, 0.900, 0.634500, MEDIUM, UNCHANGED",
            "3, 5, 5, 5, 0.634500, MEDIUM, 1.00, 0.90, 0.900, 0.700875, MEDIUM, UNCHANGED",
            "4, 5, 5, 5, 0.700875, MEDIUM, 1.00, 0.90, 0.900, 0.750656, MEDIUM, HELD_BY_MARGIN",
            "5, 5, 5, 5, 0.750656, MEDIUM, 1.00, 0.90, 0.900, 0.787992, HARD, INCREASED",
            "6, 1, 5, 1, 0.787992, HARD, 0.20, 1.00, 0.200, 0.640994, MEDIUM, DECREASED"})
    void workedExampleMatchesTheDocumentation(int step, int correct, int total, int streak, String before,
            Difficulty difficultyBefore, String performance, String credit, String attemptScore, String after,
            Difficulty difficultyAfter, DifficultyDecision decision) {
        AdaptationParameters defaults = AdaptationParameters.DEFAULTS;

        AttemptEvaluation evaluation = algorithm.evaluateAttempt(correct, total, streak, difficultyBefore, defaults);
        BigDecimal mastery = algorithm.updateMastery(new BigDecimal(before), evaluation.attemptScore(), defaults);
        DifficultySelection selection = policy.select(difficultyBefore, mastery, defaults);

        assertThat(evaluation.performanceScore()).as("performance").isEqualByComparingTo(performance);
        assertThat(evaluation.difficultyCredit()).as("credit").isEqualByComparingTo(credit);
        assertThat(evaluation.attemptScore()).as("attempt score").isEqualByComparingTo(attemptScore);
        assertThat(mastery).as("mastery").isEqualByComparingTo(after);
        assertThat(selection.newDifficulty()).isEqualTo(difficultyAfter);
        assertThat(selection.decision()).isEqualTo(decision);
    }
}
