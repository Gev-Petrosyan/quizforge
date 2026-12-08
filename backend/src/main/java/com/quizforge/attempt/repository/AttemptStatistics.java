package com.quizforge.attempt.repository;

/**
 * Aggregates over a profile's completed attempts.
 *
 * @param correctAnswers   correct answers across all completed attempts
 * @param totalQuestions   questions across all completed attempts, answered or not
 */
public record AttemptStatistics(long completedAttempts, long correctAnswers, long totalQuestions,
        long totalDurationSeconds) {
}
