package com.quizforge.quiz.controller;

import com.quizforge.profile.web.CurrentProfile;
import com.quizforge.quiz.dto.QuizDtos.GenerateQuizRequest;
import com.quizforge.quiz.dto.QuizDtos.GeneratorInfoResponse;
import com.quizforge.quiz.dto.QuizDtos.QuizResponse;
import com.quizforge.quiz.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/quizzes")
@Tag(name = "Quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @PostMapping("/generate")
    @Operation(summary = "Generate a new quiz",
            description = "Every call creates a new immutable quiz, so regenerating never alters past attempts.")
    public ResponseEntity<QuizResponse> generate(CurrentProfile profile,
            @Valid @RequestBody GenerateQuizRequest request) {
        QuizResponse quiz = quizService.generate(profile.id(), request);
        return ResponseEntity.created(URI.create("/api/quizzes/" + quiz.id())).body(quiz);
    }

    @GetMapping("/{id}")
    @Operation(summary = "A quiz without its answers")
    public QuizResponse getQuiz(CurrentProfile profile, @PathVariable long id) {
        return quizService.getQuiz(profile.id(), id);
    }

    @GetMapping("/generator")
    @Operation(summary = "Active generation provider and request limits")
    public GeneratorInfoResponse generatorInfo() {
        return quizService.generatorInfo();
    }
}
