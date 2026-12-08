package com.quizforge.shared.domain;

/**
 * Quiz difficulty. Shared by quiz generation, quizzes and the adaptation engine; declaration order
 * is the difficulty order, so {@link #harder()} and {@link #easier()} move exactly one level.
 */
public enum Difficulty {
    EASY,
    MEDIUM,
    HARD;

    public Difficulty harder() {
        return this == HARD ? HARD : values()[ordinal() + 1];
    }

    public Difficulty easier() {
        return this == EASY ? EASY : values()[ordinal() - 1];
    }

    public boolean isHarderThan(Difficulty other) {
        return compareTo(other) > 0;
    }
}
