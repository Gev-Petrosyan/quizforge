package com.quizforge.attempt.repository;

public record TopicAccuracy(long topicId, double averageAccuracy, long completedAttempts) {
}
