package com.quizforge.topic.controller;

import com.quizforge.topic.dto.TopicResponse;
import com.quizforge.topic.service.TopicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/topics")
@Tag(name = "Topics")
public class TopicController {

    private final TopicService topicService;

    public TopicController(TopicService topicService) {
        this.topicService = topicService;
    }

    @GetMapping
    @Operation(summary = "All topics, most popular first")
    public List<TopicResponse> listTopics() {
        return topicService.listTopics();
    }

    @GetMapping("/{id}")
    @Operation(summary = "A single topic")
    public TopicResponse getTopic(@PathVariable long id) {
        return topicService.getTopic(id);
    }
}
