package com.quizforge.adaptation.engine;

import com.quizforge.adaptation.model.AdaptationParameters;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Deterministic scoring and mastery update.
 *
 * <pre>
 * accuracy     = correctAnswers / totalQuestions
 * streakScore  = longestCorrectStreak / totalQuestions
 * attemptScore = accuracyWeight * accuracy + streakWeight * streakScore
 * masteryNew   = previousMasteryWeight * masteryOld + latestAttemptWeight * attemptScore   (clamped to [0, 1])
 * </pre>
 */
@Component
public class AdaptationAlgorithm {

    public AttemptEvaluation evaluateAttempt(int correctAnswers, int totalQuestions, int longestCorrectStreak,
            AdaptationParameters parameters) {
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
        BigDecimal attemptScore = Decimals.clampToUnitInterval(Decimals.weightedSum(
                parameters.accuracyWeight(), accuracy, parameters.streakWeight(), streakScore));
        return new AttemptEvaluation(correctAnswers, totalQuestions, longestCorrectStreak, accuracy, streakScore,
                attemptScore);
    }

    public BigDecimal updateMastery(BigDecimal previousMastery, BigDecimal attemptScore,
            AdaptationParameters parameters) {
        return Decimals.clampToUnitInterval(Decimals.weightedSum(
                parameters.previousMasteryWeight(), previousMastery, parameters.latestAttemptWeight(), attemptScore));
    }

    public record AttemptEvaluation(int correctAnswers, int totalQuestions, int longestCorrectStreak,
            BigDecimal accuracy, BigDecimal streakScore, BigDecimal attemptScore) {
    }
}
