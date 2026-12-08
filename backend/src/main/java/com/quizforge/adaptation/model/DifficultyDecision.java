package com.quizforge.adaptation.model;

/** Outcome of a difficulty selection, recorded on every attempt event. */
public enum DifficultyDecision {
    /** Moved one level harder. */
    INCREASED,
    /** Moved one level easier. */
    DECREASED,
    /** Mastery is inside the band of the current difficulty. */
    UNCHANGED,
    /** Mastery crossed a threshold, but not by the hysteresis margin, so the difficulty was kept. */
    HELD_BY_MARGIN,
    /** Mastery points two levels away; the difficulty moved only one level. */
    STEP_LIMITED
}
