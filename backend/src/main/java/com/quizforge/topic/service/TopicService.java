package com.quizforge.topic.service;

import com.quizforge.shared.error.ResourceNotFoundException;
import com.quizforge.topic.dto.TopicResponse;
import com.quizforge.topic.model.Topic;
import com.quizforge.topic.repository.TopicRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TopicService {

    private final TopicRepository topicRepository;

    public TopicService(TopicRepository topicRepository) {
        this.topicRepository = topicRepository;
    }

    public List<TopicResponse> listTopics() {
        return topicRepository.findAllByOrderByPopularityDescNameAsc().stream().map(TopicResponse::from).toList();
    }

    public TopicResponse getTopic(long topicId) {
        return TopicResponse.from(loadTopic(topicId));
    }

    /** Entity access for other modules that need to reference a topic (e.g. a new quiz). */
    public Topic loadTopic(long topicId) {
        return topicRepository.findById(topicId).orElseThrow(() -> new ResourceNotFoundException("topic", topicId));
    }

    public List<Topic> findAllTopics() {
        return topicRepository.findAllByOrderByPopularityDescNameAsc();
    }
}
