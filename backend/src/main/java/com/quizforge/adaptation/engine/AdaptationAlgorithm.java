package com.quizforge.adaptation.engine;

import com.quizforge.adaptation.model.AdaptationParameters;
import com.quizforge.shared.domain.Difficulty;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Deterministic scoring and mastery update.
 *
 * <pre>
 * accuracy         = correctAnswers / totalQuestions
 * streakScore      = longestCorrectStreak / totalQuestions
 * performanceScore = accuracyWeight * accuracy + streakWeight * streakScore                  (clamped to [0, 1])
 * attemptScore     = performanceScore * difficultyCredit(quizDifficulty)
 * masteryNew       = previousMasteryWeight * masteryOld + latestAttemptWeight * attemptScore   (clamped to [0, 1])
 * </pre>
 *
 * <p><b>Why a difficulty credit.</b> The learner may pick any difficulty in the Quiz Factory. Without the credit, a
 * perfect EASY quiz would raise mastery exactly as much as a perfect HARD one, so repeating easy quizzes would
 * lead to HARD without ever answering a hard question. Mastery is an exponential moving average, so repeating
 * one score converges to that score: the credit is therefore the highest mastery a level can demonstrate.
 * <ul>
 *     <li>EASY {@value #EASY_CREDIT_VALUE}: perfect easy quizzes reach the MEDIUM band but stay below the default
 *     HARD threshold (0.75 + margin 0.03), so HARD has to be earned on MEDIUM quizzes.</li>
 *     <li>MEDIUM {@value #MEDIUM_CREDIT_VALUE}: consistently strong medium results (performance of about 0.87 and
 *     above) can reach HARD.</li>
 *     <li>HARD {@value #HARD_CREDIT_VALUE}: full credit.</li>
 * </ul>
 * The credits are constants rather than tunable parameters on purpose: they encode how much evidence each level
 * provides, not a learner preference. Each event stores the credit it used, so history stays explainable even
 * if these values change.
 */
@Component
public class AdaptationAlgorithm {

    static final String EASY_CREDIT_VALUE = "0.65";
    static final String MEDIUM_CREDIT_VALUE = "0.90";
    static final String HARD_CREDIT_VALUE = "1.00";

    private static final BigDecimal EASY_CREDIT = new BigDecimal(EASY_CREDIT_VALUE);
    private static final BigDecimal MEDIUM_CREDIT = new BigDecimal(MEDIUM_CREDIT_VALUE);
    private static final BigDecimal HARD_CREDIT = new BigDecimal(HARD_CREDIT_VALUE);

    public AttemptEvaluation evaluateAttempt(int correctAnswers, int totalQuestions, int longestCorrectStreak,
            Difficulty quizDifficulty, AdaptationParameters parameters) {
        if (totalQuestions <= 0) {
            throw new IllegalArgumentException("An attempt must contain at least one question");
        }
        if (correctAnswers < 0 || correctAnswers > totalQuestions) {
            throw new IllegalArgumentException("Correct answers must be between 0 and " + totalQuestions);
        }
        if (longestCorrectStreak < 0 || longestCorrectStreak > correctAnswers) {
            throw new IllegalArgumentException("Longest streak must be between 0 and the number of correct answers");
        }
        BigDecimal accuracy = Decimals.ratio(correctAnswers, totalQuestions);
        BigDecimal streakScore = Decimals.ratio(longestCorrectStreak, totalQuestions);
        BigDecimal performanceScore = Decimals.clampToUnitInterval(Decimals.weightedSum(
                parameters.accuracyWeight(), accuracy, parameters.streakWeight(), streakScore));
        BigDecimal credit = difficultyCredit(quizDifficulty);
        BigDecimal attemptScore = Decimals.product(performanceScore, credit);
        return new AttemptEvaluation(correctAnswers, totalQuestions, longestCorrectStreak, accuracy, streakScore,
                performanceScore, quizDifficulty, credit, attemptScore);
    }

    public BigDecimal updateMastery(BigDecimal previousMastery, BigDecimal attemptScore,
            AdaptationParameters parameters) {
        return Decimals.clampToUnitInterval(Decimals.weightedSum(
                parameters.previousMasteryWeight(), previousMastery, parameters.latestAttemptWeight(), attemptScore));
    }

    /** Share of an attempt's performance that counts as evidence of mastery at this quiz difficulty. */
    public static BigDecimal difficultyCredit(Difficulty quizDifficulty) {
        return switch (quizDifficulty) {
            case EASY -> EASY_CREDIT;
            case MEDIUM -> MEDIUM_CREDIT;
            case HARD -> HARD_CREDIT;
        };
    }

    /**
     * @param performanceScore how well the quiz went, ignoring its difficulty
     * @param difficultyCredit multiplier for the quiz difficulty
     * @param attemptScore     performance × credit: the value that enters the mastery update
     */
    public record AttemptEvaluation(int correctAnswers, int totalQuestions, int longestCorrectStreak,
            BigDecimal accuracy, BigDecimal streakScore, BigDecimal performanceScore, Difficulty quizDifficulty,
            BigDecimal difficultyCredit, BigDecimal attemptScore) {
    }
}
