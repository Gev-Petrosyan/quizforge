package com.quizforge.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.profile.repository.ProfileRepository;
import com.quizforge.quiz.model.QuizQuestion;
import com.quizforge.quiz.repository.QuizRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base class for full-stack tests: HTTP layer, services, Flyway-migrated PostgreSQL. Every test works
 * under its own freshly created profile, so tests are isolated while sharing one database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    protected static final String TEST_PASSWORD = "correct horse battery";

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected JsonMapper jsonMapper;
    @Autowired
    protected ProfileRepository profileRepository;
    @Autowired
    protected QuizRepository quizRepository;
    @Autowired
    protected TransactionTemplate transactionTemplate;

    /** Bearer token of every account this test registered, by profile id. */
    private final Map<Long, String> tokens = new ConcurrentHashMap<>();

    /** Registers a fresh account through the API, exactly like a new learner, and remembers its token. */
    protected long createProfile() throws Exception {
        JsonNode response = register(uniqueUsername(), TEST_PASSWORD, "Test learner");
        long profileId = response.get("profile").get("id").asLong();
        tokens.put(profileId, response.get("token").asString());
        return profileId;
    }

    protected JsonNode register(String username, String password, String displayName) throws Exception {
        String body = jsonMapper.writeValueAsString(
                Map.of("username", username, "password", password, "displayName", displayName));
        return json(mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()));
    }

    /** Valid, unique and within the 30-character limit. */
    protected static String uniqueUsername() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }

    /** Signs the request in as the given profile, which must come from {@link #createProfile()}. */
    protected MockHttpServletRequestBuilder as(long profileId, MockHttpServletRequestBuilder request) {
        String token = tokens.get(profileId);
        if (token == null) {
            throw new IllegalArgumentException("Profile %d was not created by this test".formatted(profileId));
        }
        return withToken(token, request);
    }

    protected static MockHttpServletRequestBuilder withToken(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected JsonNode generateQuiz(long profileId, long topicId, String difficulty, int count) throws Exception {
        String body = """
                {"topicId": %d, "difficulty": "%s", "questionCount": %d}""".formatted(topicId, difficulty, count);
        return json(mockMvc.perform(as(profileId, post("/api/quizzes/generate")).content(body))
                .andExpect(status().isCreated()));
    }

    protected long startAttempt(long profileId, long quizId) throws Exception {
        return json(mockMvc.perform(as(profileId, post("/api/attempts")).content("{\"quizId\": " + quizId + "}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    protected ResultActions submit(long profileId, long attemptId, Map<Long, Long> optionByQuestion) throws Exception {
        String answers = optionByQuestion.entrySet().stream()
                .map(entry -> "{\"questionId\": %d, \"optionId\": %d}".formatted(entry.getKey(), entry.getValue()))
                .reduce((a, b) -> a + "," + b).orElse("");
        return mockMvc.perform(as(profileId, post("/api/attempts/" + attemptId + "/submit"))
                .content("{\"answers\": [" + answers + "]}"));
    }

    /** Reads the answer key straight from the database, since the API never exposes it before submission. */
    protected Map<Long, Long> answerKey(long quizId, boolean correct) {
        return transactionTemplate.execute(status -> {
            Map<Long, Long> key = new LinkedHashMap<>();
            for (QuizQuestion question : quizRepository.findById(quizId).orElseThrow().getQuestions()) {
                key.put(question.getId(), question.getOptions().stream()
                        .filter(option -> option.isCorrect() == correct)
                        .findFirst().orElseThrow().getId());
            }
            return key;
        });
    }

    /** Completes a whole MEDIUM quiz (difficulty credit 0.90) with the given number of leading correct answers. */
    protected JsonNode completeQuiz(long profileId, long topicId, int questionCount, int correctAnswers)
            throws Exception {
        return completeQuiz(profileId, topicId, "MEDIUM", questionCount, correctAnswers);
    }

    /** Completes a whole quiz of the given difficulty with the given number of leading correct answers. */
    protected JsonNode completeQuiz(long profileId, long topicId, String difficulty, int questionCount,
            int correctAnswers) throws Exception {
        long quizId = generateQuiz(profileId, topicId, difficulty, questionCount).get("id").asLong();
        long attemptId = startAttempt(profileId, quizId);
        Map<Long, Long> right = answerKey(quizId, true);
        Map<Long, Long> wrong = answerKey(quizId, false);
        Map<Long, Long> answers = new LinkedHashMap<>();
        List<Long> questionIds = List.copyOf(right.keySet());
        for (int i = 0; i < questionIds.size(); i++) {
            Long questionId = questionIds.get(i);
            answers.put(questionId, i < correctAnswers ? right.get(questionId) : wrong.get(questionId));
        }
        return json(submit(profileId, attemptId, answers).andExpect(status().isOk()));
    }
}
