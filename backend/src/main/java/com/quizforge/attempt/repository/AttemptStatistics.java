package com.quizforge.attempt.repository;

/** Aggregates over a profile's completed attempts; {@code averageAccuracy} is null when there are none. */
public record AttemptStatistics(long completedAttempts, Double averageAccuracy, long totalDurationSeconds) {
}
