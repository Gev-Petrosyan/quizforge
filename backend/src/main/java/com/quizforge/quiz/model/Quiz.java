package com.quizforge.quiz.model;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import com.quizforge.generation.GenerationModels.ProviderType;
import com.quizforge.shared.domain.Difficulty;
import com.quizforge.topic.model.Topic;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * An immutable generated quiz. It is never edited after creation, which is what lets historical
 * attempts reference its questions and options directly.
 */
@Entity
@Table(name = "quizzes")
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false, updatable = false)
    private Topic topic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Difficulty difficulty;

    @Column(name = "question_count", nullable = false, updatable = false)
    private short questionCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private ProviderType provider;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<QuizQuestion> questions = new ArrayList<>();

    protected Quiz() {
    }

    /** Builds a quiz from already-validated generated content; the generated correct index becomes a flag. */
    public static Quiz create(long profileId, Topic topic, Difficulty difficulty, ProviderType provider,
            List<GeneratedQuestion> generatedQuestions, Instant now) {
        Quiz quiz = new Quiz();
        quiz.profileId = profileId;
        quiz.topic = topic;
        quiz.difficulty = difficulty;
        quiz.provider = provider;
        quiz.createdAt = now;
        quiz.questionCount = (short) generatedQuestions.size();
        for (int position = 0; position < generatedQuestions.size(); position++) {
            quiz.questions.add(QuizQuestion.create(quiz, position, generatedQuestions.get(position)));
        }
        return quiz;
    }

    public Long getId() {
        return id;
    }

    public long getProfileId() {
        return profileId;
    }

    public Topic getTopic() {
        return topic;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public ProviderType getProvider() {
        return provider;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<QuizQuestion> getQuestions() {
        return Collections.unmodifiableList(questions);
    }
}
