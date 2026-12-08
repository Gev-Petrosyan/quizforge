package com.quizforge.attempt.repository;

import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.model.QuizAttempt;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    @EntityGraph(attributePaths = {"quiz", "quiz.topic"})
    Optional<QuizAttempt> findByIdAndProfileId(long id, long profileId);

    /** SELECT ... FOR UPDATE: a concurrent duplicate submission waits here and then sees COMPLETED. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from QuizAttempt a where a.id = :id and a.profileId = :profileId")
    Optional<QuizAttempt> findByIdAndProfileIdForUpdate(long id, long profileId);

    boolean existsByQuiz_IdAndStatus(long quizId, AttemptStatus status);

    @EntityGraph(attributePaths = {"quiz", "quiz.topic"})
    Optional<QuizAttempt> findFirstByQuiz_IdAndStatusOrderByIdAsc(long quizId, AttemptStatus status);

    @EntityGraph(attributePaths = {"quiz", "quiz.topic"})
    @Query(value = """
            select a from QuizAttempt a
            where a.profileId = :profileId and (:status is null or a.status = :status)
            order by coalesce(a.submittedAt, a.startedAt) desc, a.id desc""",
            countQuery = """
            select count(a) from QuizAttempt a
            where a.profileId = :profileId and (:status is null or a.status = :status)""")
    Page<QuizAttempt> search(long profileId, AttemptStatus status, Pageable pageable);

    long countByProfileIdAndStatus(long profileId, AttemptStatus status);

    @Query("""
            select new com.quizforge.attempt.repository.AttemptStatistics(
                count(a), avg(a.accuracy), coalesce(sum(a.durationSeconds), 0L))
            from QuizAttempt a
            where a.profileId = :profileId and a.status = com.quizforge.attempt.model.AttemptStatus.COMPLETED""")
    AttemptStatistics statistics(long profileId);

    /** Completed attempts per topic across all profiles: the observed half of topic popularity. */
    @Query("""
            select new com.quizforge.attempt.repository.TopicAttemptCount(q.topic.id, count(a))
            from QuizAttempt a join a.quiz q
            where a.status = com.quizforge.attempt.model.AttemptStatus.COMPLETED
            group by q.topic.id""")
    List<TopicAttemptCount> countCompletedByTopic();

    /** Average accuracy of the profile's completed attempts per topic. */
    @Query("""
            select new com.quizforge.attempt.repository.TopicAccuracy(q.topic.id, avg(a.accuracy), count(a))
            from QuizAttempt a join a.quiz q
            where a.profileId = :profileId and a.status = com.quizforge.attempt.model.AttemptStatus.COMPLETED
            group by q.topic.id""")
    List<TopicAccuracy> accuracyByTopic(long profileId);
}
