package com.quizforge.topic.repository;

import com.quizforge.topic.model.Topic;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, Long> {

    List<Topic> findAllByOrderByPopularityDescNameAsc();
}
