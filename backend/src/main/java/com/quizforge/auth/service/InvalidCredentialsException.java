package com.quizforge.auth.service;

import com.quizforge.shared.error.ApiException;
import org.springframework.http.HttpStatus;

/** Same response for an unknown username and a wrong password, so accounts cannot be enumerated. */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "The username or password is incorrect.");
    }
}
