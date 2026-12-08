package com.quizforge.quiz.model;

import com.quizforge.generation.GenerationModels.GeneratedQuestion;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "quiz_questions")
public class QuizQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false, updatable = false)
    private Quiz quiz;

    @Column(nullable = false, updatable = false)
    private short position;

    @Column(nullable = false, updatable = false, length = 600)
    private String text;

    @Column(nullable = false, updatable = false, length = 1200)
    private String explanation;

    @Column(name = "source_title", updatable = false, length = 200)
    private String sourceTitle;

    @Column(name = "source_url", updatable = false, length = 500)
    private String sourceUrl;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<QuizOption> options = new ArrayList<>();

    protected QuizQuestion() {
    }

    static QuizQuestion create(Quiz quiz, int position, GeneratedQuestion generated) {
        QuizQuestion question = new QuizQuestion();
        question.quiz = quiz;
        question.position = (short) position;
        question.text = generated.text().strip();
        question.explanation = generated.explanation().strip();
        question.sourceTitle = generated.sourceTitle();
        question.sourceUrl = generated.sourceUrl();
        List<String> optionTexts = generated.options();
        for (int optionPosition = 0; optionPosition < optionTexts.size(); optionPosition++) {
            boolean correct = optionPosition == generated.correctOptionIndex();
            question.options.add(new QuizOption(question, optionPosition, optionTexts.get(optionPosition).strip(),
                    correct));
        }
        return question;
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getText() {
        return text;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getSourceTitle() {
        return sourceTitle;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public List<QuizOption> getOptions() {
        return Collections.unmodifiableList(options);
    }

    public Optional<QuizOption> findOption(long optionId) {
        return options.stream().filter(option -> option.getId() == optionId).findFirst();
    }

    public QuizOption getCorrectOption() {
        return options.stream().filter(QuizOption::isCorrect).findFirst()
                .orElseThrow(() -> new IllegalStateException("Question " + id + " has no correct option"));
    }
}
