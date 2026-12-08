package com.quizforge.shared.error;

import org.springframework.http.HttpStatus;

/** The request is valid but conflicts with the current state of the resource (e.g. a second submission). */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
