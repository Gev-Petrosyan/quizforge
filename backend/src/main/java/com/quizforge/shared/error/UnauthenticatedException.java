package com.quizforge.shared.error;

import org.springframework.http.HttpStatus;

/** The request has no valid sign-in: the token is missing, unknown, revoked or expired. */
public class UnauthenticatedException extends ApiException {

    public static final String CODE = "UNAUTHENTICATED";
    public static final String MESSAGE = "Sign in to continue.";

    public UnauthenticatedException() {
        super(HttpStatus.UNAUTHORIZED, CODE, MESSAGE);
    }
}
