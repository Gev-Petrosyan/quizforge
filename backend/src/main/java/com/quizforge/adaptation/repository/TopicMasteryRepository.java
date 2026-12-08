package com.quizforge.adaptation.repository;

import com.quizforge.adaptation.model.TopicMastery;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TopicMasteryRepository extends JpaRepository<TopicMastery, Long> {

    Optional<TopicMastery> findByProfileIdAndTopicId(long profileId, long topicId);

    List<TopicMastery> findAllByProfileId(long profileId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TopicMastery m where m.profileId = :profileId")
    int deleteAllByProfileId(long profileId);
}
