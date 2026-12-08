package com.quizforge.quiz.repository;

import com.quizforge.quiz.model.Quiz;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    @EntityGraph(attributePaths = "topic")
    Optional<Quiz> findByIdAndProfileId(long id, long profileId);
}
