package com.quizforge.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a resource does not exist or belongs to another profile. Both cases produce the same
 * response so the API never reveals whether another profile's resource exists.
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resourceName, Object id) {
        super(HttpStatus.NOT_FOUND, resourceName.toUpperCase().replace(' ', '_') + "_NOT_FOUND",
                "%s %s was not found.".formatted(capitalize(resourceName), id));
    }

    private static String capitalize(String value) {
        return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
