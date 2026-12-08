package com.quizforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import com.quizforge.attempt.model.AttemptStatus;
import com.quizforge.attempt.repository.QuizAttemptRepository;
import com.quizforge.support.IntegrationTest;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

class QuizCompletionFlowIT extends IntegrationTest {

    private static final long JAVA_CORE = 1L;

    @Autowired
    private QuizAttemptRepository attemptRepository;
    @Autowired
    private TopicMasteryRepository masteryRepository;
    @Autowired
    private AdaptationEventRepository eventRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void demoProviderGeneratesAndPersistsAQuizWithoutRevealingAnswers() throws Exception {
        long profile = createProfile();

        JsonNode quiz = generateQuiz(profile, JAVA_CORE, "HARD", 6);

        assertThat(quiz.get("provider").asString()).isEqualTo("DEMO");
        assertThat(quiz.get("questions")).hasSize(6);
        assertThat(quiz.toString()).doesNotContain("\"correct\"", "explanation");
        Map<Long, Long> key = answerKey(quiz.get("id").asLong(), true);
        assertThat(key).hasSize(6);
        mockMvc.perform(as(profile, get("/api/quizzes/" + quiz.get("id").asLong())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.difficulty").value("HARD"));
    }

    @Test
    void completingAQuizScoresOnTheServerAndUpdatesAdaptationAtomically() throws Exception {
        long profile = createProfile();

        JsonNode result = completeQuiz(profile, JAVA_CORE, 5, 5);

        assertThat(result.get("status").asString()).isEqualTo("COMPLETED");
        assertThat(result.at("/result/correctCount").asInt()).isEqualTo(5);
        assertThat(result.at("/result/accuracy").decimalValue()).isEqualByComparingTo("1");
        assertThat(result.at("/adaptation/previousMastery").decimalValue()).isEqualByComparingTo("0.5");
        assertThat(result.at("/adaptation/performanceScore").decimalValue()).isEqualByComparingTo("1");
        assertThat(result.at("/adaptation/quizDifficulty").asString()).isEqualTo("MEDIUM");
        assertThat(result.at("/adaptation/difficultyCredit").decimalValue()).isEqualByComparingTo("0.90");
        assertThat(result.at("/adaptation/attemptScore").decimalValue()).isEqualByComparingTo("0.9");
        // 0.75 * 0.5 + 0.25 * 0.9 = 0.6
        assertThat(result.at("/adaptation/newMastery").decimalValue()).isEqualByComparingTo("0.6");
        assertThat(result.at("/questions/0/explanation").asString()).isNotBlank();
        assertThat(result.at("/questions/0/correct").asBoolean()).isTrue();

        long attemptId = result.get("id").asLong();
        assertThat(attemptRepository.findById(attemptId).orElseThrow().getStatus()).isEqualTo(AttemptStatus.COMPLETED);
        assertThat(masteryRepository.findByProfileIdAndTopicId(profile, JAVA_CORE).orElseThrow().getMastery())
                .isEqualByComparingTo("0.6");
        assertThat(eventRepository.findByAttemptIdAndProfileId(attemptId, profile)).hasValueSatisfying(event -> {
            assertThat(event.getQuizDifficulty()).hasToString("MEDIUM");
            assertThat(event.getDifficultyCredit()).isEqualByComparingTo("0.90");
        });
    }

    @Test
    void zeroCorrectAnswersAreScoredAndPersisted() throws Exception {
        long profile = createProfile();

        JsonNode result = completeQuiz(profile, JAVA_CORE, 4, 0);

        assertThat(result.at("/result/correctCount").asInt()).isZero();
        assertThat(result.at("/result/incorrectCount").asInt()).isEqualTo(4);
        assertThat(result.at("/adaptation/newMastery").decimalValue()).isEqualByComparingTo("0.375");
        assertThat(result.at("/adaptation/decision").asString()).isEqualTo("HELD_BY_MARGIN");
    }

    @Test
    void dashboardAccuracyCountsAnswersNotQuizzes() throws Exception {
        long profile = createProfile();
        completeQuiz(profile, JAVA_CORE, 3, 3);
        completeQuiz(profile, JAVA_CORE, 8, 0);

        // 3 of 11 answers correct; averaging the two quizzes (100 % and 0 %) would wrongly give 50 %
        mockMvc.perform(as(profile, get("/api/dashboard")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statistics.completedQuizzes").value(2))
                .andExpect(jsonPath("$.statistics.averageAccuracy").value(0.272727));
    }

    @Test
    void aQuizHasOneAttemptThatCanBeResumedButNotRetaken() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "EASY", 3).get("id").asLong();

        long attemptId = startAttempt(profile, quizId);
        assertThat(startAttempt(profile, quizId)).as("a second start resumes the same attempt").isEqualTo(attemptId);

        submit(profile, attemptId, answerKey(quizId, false)).andExpect(status().isOk());
        // The results revealed the answer key; scoring a retake would inflate mastery.
        mockMvc.perform(as(profile, post("/api/attempts")).content("{\"quizId\": " + quizId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUIZ_ALREADY_COMPLETED"));
        assertThat(eventRepository.countByProfileId(profile)).isEqualTo(1);
    }

    @Test
    void aLeftoverSecondAttemptFromBeforeTheRuleCannotScoreACompletedQuizAgain() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);
        // Databases from before the one-attempt rule can hold a second in-progress attempt for the same quiz.
        Long leftoverId = jdbcTemplate.queryForObject("""
                insert into quiz_attempts (profile_id, quiz_id, status, started_at, total_questions, version)
                values (?, ?, 'IN_PROGRESS', now(), 3, 0) returning id""", Long.class, profile, quizId);

        submit(profile, attemptId, answerKey(quizId, false)).andExpect(status().isOk());
        // The results revealed the answer key, so the leftover attempt must not be scored.
        submit(profile, leftoverId, answerKey(quizId, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUIZ_ALREADY_COMPLETED"));
        assertThat(eventRepository.countByProfileId(profile)).isEqualTo(1);
    }

    @Test
    void concurrentStartsOfOneQuizCreateASingleAttempt() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "EASY", 3).get("id").asLong();
        Callable<Long> start = () -> startAttempt(profile, quizId);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Long> first = pool.submit(start);
            Future<Long> second = pool.submit(start);
            assertThat(first.get()).isEqualTo(second.get());
        }
    }

    @Test
    void secondSubmissionOfTheSameAttemptIsRejected() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);
        Map<Long, Long> answers = answerKey(quizId, true);

        submit(profile, attemptId, answers).andExpect(status().isOk());
        submit(profile, attemptId, answers)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ATTEMPT_ALREADY_SUBMITTED"));

        assertThat(eventRepository.countByProfileId(profile)).isEqualTo(1);
        assertThat(masteryRepository.findByProfileIdAndTopicId(profile, JAVA_CORE).orElseThrow().getAttemptsCount())
                .isEqualTo(1);
    }

    @Test
    void concurrentDuplicateSubmissionsCompleteTheAttemptExactlyOnce() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);
        Map<Long, Long> answers = answerKey(quizId, true);
        Callable<Integer> submission = () -> submit(profile, attemptId, answers).andReturn().getResponse().getStatus();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = pool.submit(submission);
            Future<Integer> second = pool.submit(submission);
            assertThat(java.util.List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
        }
        assertThat(eventRepository.countByProfileId(profile)).isEqualTo(1);
    }

    @Test
    void completedAttemptRevealsAnswersButInProgressAttemptDoesNot() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, JAVA_CORE, "MEDIUM", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);

        mockMvc.perform(as(profile, get("/api/attempts/" + attemptId)))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist())
                .andExpect(jsonPath("$.result").doesNotExist());

        submit(profile, attemptId, answerKey(quizId, false)).andExpect(status().isOk());

        mockMvc.perform(as(profile, get("/api/attempts/" + attemptId)))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.questions[0].explanation").isNotEmpty())
                .andExpect(jsonPath("$.adaptation.reason").isNotEmpty());
        mockMvc.perform(as(profile, get("/api/attempts?status=COMPLETED")))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void dashboardReflectsCompletedAttempts() throws Exception {
        long profile = createProfile();
        completeQuiz(profile, JAVA_CORE, 4, 1);

        mockMvc.perform(as(profile, get("/api/dashboard")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statistics.completedQuizzes").value(1))
                .andExpect(jsonPath("$.statistics.averageAccuracy").value(0.25))
                .andExpect(jsonPath("$.weakAreas[0].topic.slug").value("java-core"))
                .andExpect(jsonPath("$.recommendation.topic.slug").value("java-core"))
                .andExpect(jsonPath("$.recentAttempts.length()").value(1));
    }
}
