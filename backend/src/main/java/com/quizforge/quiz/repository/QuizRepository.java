package com.quizforge.quiz.repository;

import com.quizforge.quiz.model.Quiz;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    @EntityGraph(attributePaths = "topic")
    Optional<Quiz> findByIdAndProfileId(long id, long profileId);

    /** SELECT ... FOR UPDATE: serializes attempt starts on one quiz, so two tabs cannot both open an attempt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quiz q where q.id = :id and q.profileId = :profileId")
    Optional<Quiz> findByIdAndProfileIdForUpdate(long id, long profileId);
}
