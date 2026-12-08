package com.quizforge.shared.domain;

/** Question-count limits shared by quiz generation requests and profile preferences. */
public final class QuizLimits {

    public static final int MIN_QUESTIONS = 3;
    public static final int MAX_QUESTIONS = 8;
    public static final int MAX_SOURCE_CONTEXT_LENGTH = 2000;
    public static final int OPTIONS_PER_QUESTION = 4;

    private QuizLimits() {
    }
}
