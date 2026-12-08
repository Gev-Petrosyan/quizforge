package com.quizforge.quiz.service;

import com.quizforge.generation.GenerationModels.GenerationRequest;
import com.quizforge.generation.GenerationModels.GenerationResult;
import com.quizforge.generation.QuizGenerationService;
import com.quizforge.quiz.dto.QuizDtos.GenerateQuizRequest;
import com.quizforge.quiz.dto.QuizDtos.GeneratorInfoResponse;
import com.quizforge.quiz.dto.QuizDtos.QuizResponse;
import com.quizforge.quiz.dto.QuizMapper;
import com.quizforge.quiz.model.Quiz;
import com.quizforge.quiz.repository.QuizRepository;
import com.quizforge.shared.domain.QuizLimits;
import com.quizforge.shared.error.ResourceNotFoundException;
import com.quizforge.topic.model.Topic;
import com.quizforge.topic.service.TopicService;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuizService {

    private final QuizRepository quizRepository;
    private final TopicService topicService;
    private final QuizGenerationService generationService;
    private final Clock clock;

    public QuizService(QuizRepository quizRepository, TopicService topicService,
            QuizGenerationService generationService, Clock clock) {
        this.quizRepository = quizRepository;
        this.topicService = topicService;
        this.generationService = generationService;
        this.clock = clock;
    }

    /**
     * Deliberately not transactional: a slow AI call must not hold a database connection. The quiz graph
     * is persisted afterwards in a single insert transaction by the repository.
     */
    public QuizResponse generate(long profileId, GenerateQuizRequest request) {
        Topic topic = topicService.loadTopic(request.topicId());
        GenerationRequest generationRequest = new GenerationRequest(topic.getSlug(), topic.getName(),
                topic.getDescription(), request.difficulty(), request.questionCount(), request.sourceContext());
        GenerationResult result = generationService.generate(generationRequest);
        Quiz quiz = Quiz.create(profileId, topic, request.difficulty(), result.provider(), result.quiz().questions(),
                clock.instant());
        return QuizMapper.toResponse(quizRepository.save(quiz));
    }

    @Transactional(readOnly = true)
    public QuizResponse getQuiz(long profileId, long quizId) {
        return QuizMapper.toResponse(loadOwnedQuiz(profileId, quizId));
    }

    /** Entity access for the attempt module; ownership is enforced here so callers cannot bypass it. */
    @Transactional(readOnly = true)
    public Quiz loadOwnedQuiz(long profileId, long quizId) {
        return quizRepository.findByIdAndProfileId(quizId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("quiz", quizId));
    }

    /** Like {@link #loadOwnedQuiz}, but holds a row lock until the caller's transaction ends. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Quiz lockOwnedQuiz(long profileId, long quizId) {
        return quizRepository.findByIdAndProfileIdForUpdate(quizId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("quiz", quizId));
    }

    public GeneratorInfoResponse generatorInfo() {
        return new GeneratorInfoResponse(generationService.activeProvider(), QuizLimits.MIN_QUESTIONS,
                QuizLimits.MAX_QUESTIONS, QuizLimits.MAX_SOURCE_CONTEXT_LENGTH);
    }
}
