package com.quizforge.shared.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * The request is well-formed but breaks a domain rule (an answer for a question outside the quiz,
 * adaptation weights that do not sum to one, ...). Carries every violation, not only the first.
 */
public class BusinessRuleViolationException extends ApiException {

    private final List<String> violations;

    public BusinessRuleViolationException(String code, String message, List<String> violations) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, code, message);
        this.violations = List.copyOf(violations);
    }

    public List<String> violations() {
        return violations;
    }
}
