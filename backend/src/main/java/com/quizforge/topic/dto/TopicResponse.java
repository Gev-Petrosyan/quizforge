package com.quizforge.topic.dto;

import com.quizforge.topic.model.Topic;

public record TopicResponse(long id, String slug, String name, String description, String category, int popularity) {

    public static TopicResponse from(Topic topic) {
        return new TopicResponse(topic.getId(), topic.getSlug(), topic.getName(), topic.getDescription(),
                topic.getCategory(), topic.getPopularity());
    }
}
