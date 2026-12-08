package com.quizforge.adaptation.repository;

import com.quizforge.adaptation.model.AdaptationEvent;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AdaptationEventRepository extends JpaRepository<AdaptationEvent, Long> {

    /** Newest first. {@code topicId} and {@code epoch} are optional filters (null means "any"). */
    @Query("""
            select e from AdaptationEvent e
            where e.profileId = :profileId
              and (:topicId is null or e.topicId = :topicId)
              and (:epoch is null or e.epoch = :epoch)
            order by e.id desc""")
    Page<AdaptationEvent> search(long profileId, Long topicId, Integer epoch, Pageable pageable);

    Optional<AdaptationEvent> findByAttemptIdAndProfileId(long attemptId, long profileId);

    long countByProfileId(long profileId);
}
