package com.quizforge.profile.web;

/**
 * The signed-in profile a request acts on. The bearer-token filter stores it as the security principal and
 * {@link CurrentProfileArgumentResolver} hands it to controllers. Services receive the id explicitly and
 * enforce ownership.
 */
public record CurrentProfile(long id) {
}
