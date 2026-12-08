package com.quizforge.quiz.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "quiz_options")
public class QuizOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false, updatable = false)
    private QuizQuestion question;

    @Column(nullable = false, updatable = false)
    private short position;

    @Column(nullable = false, updatable = false, length = 250)
    private String text;

    @Column(name = "is_correct", nullable = false, updatable = false)
    private boolean correct;

    protected QuizOption() {
    }

    QuizOption(QuizQuestion question, int position, String text, boolean correct) {
        this.question = question;
        this.position = (short) position;
        this.text = text;
        this.correct = correct;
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

    public boolean isCorrect() {
        return correct;
    }
}
