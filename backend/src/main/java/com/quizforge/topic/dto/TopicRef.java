package com.quizforge.topic.dto;

import com.quizforge.topic.model.Topic;

/** Compact topic reference embedded in other modules' responses. */
public record TopicRef(long id, String slug, String name) {

    public static TopicRef from(Topic topic) {
        return new TopicRef(topic.getId(), topic.getSlug(), topic.getName());
    }
}
