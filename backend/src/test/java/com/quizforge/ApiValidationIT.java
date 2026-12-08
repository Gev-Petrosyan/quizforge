package com.quizforge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.support.IntegrationTest;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class ApiValidationIT extends IntegrationTest {

    @Test
    void generationRequestIsValidatedField() throws Exception {
        long profile = createProfile();

        mockMvc.perform(as(profile, post("/api/quizzes/generate")).content("{\"topicId\": 1, \"questionCount\": 50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations", Matchers.hasItems(
                        "difficulty: must not be null", "questionCount: must be less than or equal to 8")));
    }

    @Test
    void malformedJsonAndUnknownEnumValuesAreBadRequests() throws Exception {
        long profile = createProfile();

        mockMvc.perform(as(profile, post("/api/quizzes/generate")).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mockMvc.perform(as(profile, post("/api/quizzes/generate"))
                        .content("{\"topicId\": 1, \"difficulty\": \"EXTREME\", \"questionCount\": 5}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingResourcesReturnNotFound() throws Exception {
        long profile = createProfile();

        mockMvc.perform(as(profile, get("/api/quizzes/999999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QUIZ_NOT_FOUND"));
        mockMvc.perform(as(profile, post("/api/attempts")).content("{\"quizId\": 999999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(profile, post("/api/quizzes/generate"))
                        .content("{\"topicId\": 999, \"difficulty\": \"EASY\", \"questionCount\": 3}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TOPIC_NOT_FOUND"));
    }

    @Test
    void anotherProfilesQuizAndAttemptAreInvisible() throws Exception {
        long owner = createProfile();
        long intruder = createProfile();
        long quizId = generateQuiz(owner, 1, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(owner, quizId);

        mockMvc.perform(as(intruder, get("/api/quizzes/" + quizId))).andExpect(status().isNotFound());
        mockMvc.perform(as(intruder, post("/api/attempts")).content("{\"quizId\": " + quizId + "}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(intruder, get("/api/attempts/" + attemptId))).andExpect(status().isNotFound());
        submit(intruder, attemptId, answerKey(quizId, true))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ATTEMPT_NOT_FOUND"));
        // The owner can still submit: the intruder's request changed nothing.
        submit(owner, attemptId, answerKey(quizId, true)).andExpect(status().isOk());
    }

    @Test
    void submissionsWithInvalidOrEmptyAnswersAreRejected() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, 1, "EASY", 3).get("id").asLong();
        long otherQuizId = generateQuiz(profile, 1, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);
        Map.Entry<Long, Long> foreign = answerKey(otherQuizId, true).entrySet().iterator().next();

        submit(profile, attemptId, Map.of())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EMPTY_SUBMISSION"));
        submit(profile, attemptId, Map.of(foreign.getKey(), foreign.getValue()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_SUBMISSION"));
        mockMvc.perform(as(profile, post("/api/attempts/" + attemptId + "/submit"))
                        .content("{\"answers\": [{\"questionId\": null, \"optionId\": 1}]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(as(profile, get("/api/attempts/" + attemptId)))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void requestsWithoutValidTokenAreRejected() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(withToken("not-a-real-token", get("/api/dashboard")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void openApiDocumentIsPublished() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/attempts/{id}/submit']").exists());
    }
}
