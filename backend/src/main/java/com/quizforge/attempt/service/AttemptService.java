package com.quizforge.attempt.service;

import com.quizforge.adaptation.dto.AdaptationDtos.AdaptationChange;
import com.quizforge.adaptation.service.AdaptationService;
import com.quizforge.adaptation.service.AdaptationService.CompletedAttempt;
import com.quizforge.attempt.dto.AttemptDtos.AnswerRequest;
import com.quizforge.attempt.dto.AttemptDtos.AttemptDetailResponse;
import com.quizforge.attempt.dto.AttemptDtos.AttemptSummary;
import com.quizforge.attempt.dto.AttemptDtos.SubmitAttemptRequest;
import com.quizforge.attempt.dto.AttemptMapper;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.model.QuizAttempt;
import com.quizforge.attempt.repository.QuizAttemptRepository;
import com.quizforge.attempt.service.QuizScoringService.ScoringResult;
import com.quizforge.attempt.service.QuizScoringService.SubmittedAnswer;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.service.QuizService;
import com.quizforge.shared.error.ConflictException;
import com.quizforge.shared.error.ResourceNotFoundException;
import com.quizforge.shared.web.PageResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptService {

    private final QuizAttemptRepository attemptRepository;
    private final QuizService quizService;
    private final QuizScoringService scoringService;
    private final AdaptationService adaptationService;
    private final Clock clock;

    public AttemptService(QuizAttemptRepository attemptRepository, QuizService quizService,
            QuizScoringService scoringService, AdaptationService adaptationService, Clock clock) {
        this.attemptRepository = attemptRepository;
        this.quizService = quizService;
        this.scoringService = scoringService;
        this.adaptationService = adaptationService;
        this.clock = clock;
    }

    /**
     * Starts the quiz's only attempt, or resumes it if it is already in progress (a reload or a second tab).
     *
     * <p>A quiz can be completed once. Its results reveal the answer key, so a second attempt would score answers
     * the learner has already seen and inflate mastery; practising again means generating a new quiz. The quiz
     * row is locked first, so two simultaneous starts cannot both create an attempt.
     */
    @Transactional
    public AttemptDetailResponse start(long profileId, long quizId) {
        Quiz quiz = quizService.lockOwnedQuiz(profileId, quizId);
        rejectIfQuizCompleted(quizId);
        QuizAttempt attempt = attemptRepository
                .findFirstByQuiz_IdAndStatusOrderByIdAsc(quizId, AttemptStatus.IN_PROGRESS)
                .orElseGet(() -> attemptRepository.save(QuizAttempt.start(profileId, quiz, clock.instant())));
        return AttemptMapper.toDetail(attempt, null);
    }

    /**
     * Scores the attempt and updates adaptation in one transaction. The attempt row is locked first, so a
     * duplicate submission (double click, retry, second tab) waits and is then rejected as a conflict.
     *
     * <p>The quiz row is locked next and checked for a completed attempt. New data has one attempt per quiz, but
     * databases from before that rule can hold a second in-progress attempt for a quiz whose answer key was
     * already revealed; without the check it would be scored again and inflate mastery. Lock order is attempt,
     * then quiz; {@link #start} takes only the quiz lock, so the two cannot deadlock.
     */
    @Transactional
    public AttemptDetailResponse submit(long profileId, long attemptId, SubmitAttemptRequest request) {
        QuizAttempt attempt = attemptRepository.findByIdAndProfileIdForUpdate(attemptId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("attempt", attemptId));
        if (attempt.isCompleted()) {
            throw new ConflictException("ATTEMPT_ALREADY_SUBMITTED", "This attempt has already been submitted.");
        }
        Quiz quiz = quizService.lockOwnedQuiz(profileId, attempt.getQuiz().getId());
        rejectIfQuizCompleted(quiz.getId());
        ScoringResult scoring = scoringService.score(quiz, toSubmittedAnswers(request.answers()));
        Instant now = clock.instant();

        AdaptationChange change = adaptationService.applyCompletedAttempt(new CompletedAttempt(profileId,
                quiz.getTopic().getId(), attempt.getId(), quiz.getDifficulty(), scoring.correctCount(),
                scoring.totalQuestions(), scoring.longestCorrectStreak()));
        attempt.complete(scoring, change.accuracy(), change.attemptScore(), now);
        return AttemptMapper.toDetail(attempt, change);
    }

    @Transactional(readOnly = true)
    public AttemptDetailResponse get(long profileId, long attemptId) {
        QuizAttempt attempt = attemptRepository.findByIdAndProfileId(attemptId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("attempt", attemptId));
        AdaptationChange change = attempt.isCompleted()
                ? adaptationService.findChangeForAttempt(profileId, attemptId).orElse(null)
                : null;
        return AttemptMapper.toDetail(attempt, change);
    }

    @Transactional(readOnly = true)
    public PageResponse<AttemptSummary> list(long profileId, AttemptStatus status, Pageable pageable) {
        return PageResponse.from(attemptRepository.search(profileId, status, pageable), AttemptMapper::toSummary);
    }

    /** Callers hold the quiz row lock, so no other attempt of this quiz can complete concurrently. */
    private void rejectIfQuizCompleted(long quizId) {
        if (attemptRepository.existsByQuiz_IdAndStatus(quizId, AttemptStatus.COMPLETED)) {
            throw new ConflictException("QUIZ_ALREADY_COMPLETED",
                    "This quiz has already been completed. Generate a new quiz to practise again.");
        }
    }

    private static List<SubmittedAnswer> toSubmittedAnswers(List<AnswerRequest> answers) {
        return answers.stream().map(answer -> new SubmittedAnswer(answer.questionId(), answer.optionId())).toList();
    }
}
