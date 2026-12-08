package com.quizforge.adaptation.engine;

import static org.assertj.core.api.Assertions.assertThat;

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
 */
class DocumentedExampleTest {

    private final AdaptationAlgorithm algorithm = new AdaptationAlgorithm();
    private final DifficultyPolicy policy = new DifficultyPolicy();

    @ParameterizedTest(name = "step {0}")
    @CsvSource({
            // step, correct, total, streak, mastery before, difficulty before, attempt score, mastery after, difficulty after, decision
            "1, 4, 5, 3, 0.500000, MEDIUM, 0.76, 0.565000, MEDIUM, UNCHANGED",
            "2, 5, 5, 5, 0.565000, MEDIUM, 1.00, 0.673750, MEDIUM, UNCHANGED",
            "3, 5, 5, 5, 0.673750, MEDIUM, 1.00, 0.755312, MEDIUM, HELD_BY_MARGIN",
            "4, 5, 5, 5, 0.755312, MEDIUM, 1.00, 0.816484, HARD, INCREASED",
            "5, 1, 5, 1, 0.816484, HARD, 0.20, 0.662363, MEDIUM, DECREASED"})
    void workedExampleMatchesTheDocumentation(int step, int correct, int total, int streak, String before,
            Difficulty difficultyBefore, String attemptScore, String after, Difficulty difficultyAfter,
            DifficultyDecision decision) {
        AdaptationParameters defaults = AdaptationParameters.DEFAULTS;

        BigDecimal score = algorithm.evaluateAttempt(correct, total, streak, defaults).attemptScore();
        BigDecimal mastery = algorithm.updateMastery(new BigDecimal(before), score, defaults);
        DifficultySelection selection = policy.select(difficultyBefore, mastery, defaults);

        assertThat(score).as("attempt score").isEqualByComparingTo(attemptScore);
        assertThat(mastery).as("mastery").isEqualByComparingTo(after);
        assertThat(selection.newDifficulty()).isEqualTo(difficultyAfter);
        assertThat(selection.decision()).isEqualTo(decision);
    }
}
