package com.quizforge.generation;

import java.util.List;

/** Provider output that failed structural or semantic validation. Internal: never shown verbatim to users. */
public class InvalidGeneratedContentException extends RuntimeException {

    private final List<String> violations;

    public InvalidGeneratedContentException(List<String> violations) {
        super("Generated quiz failed validation: " + String.join("; ", violations));
        this.violations = List.copyOf(violations);
    }

    public InvalidGeneratedContentException(String violation, Throwable cause) {
        super("Generated quiz failed validation: " + violation, cause);
        this.violations = List.of(violation);
    }

    public List<String> violations() {
        return violations;
    }
}
