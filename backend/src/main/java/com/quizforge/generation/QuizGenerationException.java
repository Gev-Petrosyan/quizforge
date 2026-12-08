package com.quizforge.generation;

import com.quizforge.shared.error.ApiException;
import org.springframework.http.HttpStatus;

/**
 * Client-facing generation failure. Messages are written for learners; provider details (status codes,
 * raw responses, credentials) are logged server-side only.
 */
public class QuizGenerationException extends ApiException {

    private QuizGenerationException(HttpStatus status, String code, String message, Throwable cause) {
        super(status, code, message, cause);
    }

    public static QuizGenerationException unavailable(Throwable cause) {
        return new QuizGenerationException(HttpStatus.SERVICE_UNAVAILABLE, "GENERATION_UNAVAILABLE",
                "The AI provider is not reachable right now. Please try again in a moment.", cause);
    }

    public static QuizGenerationException rateLimited(Throwable cause) {
        return new QuizGenerationException(HttpStatus.SERVICE_UNAVAILABLE, "GENERATION_RATE_LIMITED",
                "The AI provider is receiving too many requests. Please wait a minute and try again.", cause);
    }

    public static QuizGenerationException misconfigured(Throwable cause) {
        return new QuizGenerationException(HttpStatus.SERVICE_UNAVAILABLE, "GENERATION_MISCONFIGURED",
                "The AI provider rejected the server's credentials. Check the AI configuration or use demo mode.",
                cause);
    }

    public static QuizGenerationException refused() {
        return new QuizGenerationException(HttpStatus.UNPROCESSABLE_CONTENT, "GENERATION_REFUSED",
                "The AI provider declined to generate this quiz. Try a different topic or source text.", null);
    }

    public static QuizGenerationException invalidOutput(Throwable cause) {
        return new QuizGenerationException(HttpStatus.BAD_GATEWAY, "GENERATION_INVALID_OUTPUT",
                "The generated quiz did not pass quality checks. Please try generating again.", cause);
    }

    public static QuizGenerationException unsupported(String message) {
        return new QuizGenerationException(HttpStatus.UNPROCESSABLE_CONTENT, "GENERATION_UNSUPPORTED", message, null);
    }
}
