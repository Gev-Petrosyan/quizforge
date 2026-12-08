package com.quizforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

class AuthFlowIT extends IntegrationTest {

    @Test
    void registrationSignsInAndCreatesDefaultSettings() throws Exception {
        String username = uniqueUsername();
        JsonNode response = register(username.toUpperCase(), TEST_PASSWORD, "  Ada Lovelace ");

        assertThat(response.get("token").asString()).hasSize(43);
        assertThat(response.get("expiresAt").asString()).isNotBlank();
        assertThat(response.get("profile").get("username").asString()).isEqualTo(username);
        assertThat(response.get("profile").get("displayName").asString()).isEqualTo("Ada Lovelace");

        String token = response.get("token").asString();
        mockMvc.perform(withToken(token, get("/api/profile")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.preferredQuestionCount").value(5));
        mockMvc.perform(withToken(token, get("/api/adaptation")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.epoch").value(1))
                .andExpect(jsonPath("$.parameters.initialMastery").value(0.5));
    }

    @Test
    void usernamesAreUniqueIgnoringCase() throws Exception {
        String username = uniqueUsername();
        register(username, TEST_PASSWORD, "First");

        registerRequest(username.toUpperCase(), TEST_PASSWORD, "Second")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void theDemoUsernameIsReservedEvenWhileTheDemoAccountIsDisabled() throws Exception {
        // The demo account's password is reset at startup, so nobody else may own that name.
        registerRequest("Demo", TEST_PASSWORD, "Impostor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void registrationValidatesEveryField() throws Exception {
        registerRequest("a b", "short", " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations", Matchers.hasSize(3)));

        // 25 three-byte characters: within the 72-character limit but over BCrypt's 72-byte limit.
        registerRequest(uniqueUsername(), "€".repeat(25), "Learner")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    }

    @Test
    void loginIssuesNewTokenAndRejectsBadCredentialsUniformly() throws Exception {
        String username = uniqueUsername();
        String firstToken = register(username, TEST_PASSWORD, "Learner").get("token").asString();

        JsonNode login = json(loginRequest("  " + username.toUpperCase() + " ", TEST_PASSWORD)
                .andExpect(status().isOk()));
        String secondToken = login.get("token").asString();
        assertThat(secondToken).isNotEqualTo(firstToken);
        mockMvc.perform(withToken(secondToken, get("/api/dashboard"))).andExpect(status().isOk());
        mockMvc.perform(withToken(firstToken, get("/api/dashboard"))).andExpect(status().isOk());

        String wrongPassword = loginRequest(username, "wrong password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andReturn().getResponse().getContentAsString();
        String unknownUser = loginRequest(uniqueUsername(), TEST_PASSWORD)
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(jsonMapper.readTree(unknownUser).get("detail"))
                .isEqualTo(jsonMapper.readTree(wrongPassword).get("detail"));
    }

    @Test
    void repeatedFailedSignInsLockTheUsernameOut() throws Exception {
        String username = uniqueUsername();
        register(username, TEST_PASSWORD, "Learner");
        for (int i = 0; i < 5; i++) {
            loginRequest(username, "wrong password").andExpect(status().isUnauthorized());
        }

        loginRequest(username.toUpperCase(), TEST_PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_SIGN_IN_ATTEMPTS"));
        loginRequest(uniqueUsername(), TEST_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void aBurstOfParallelGuessesCannotExceedTheFailureLimit() throws Exception {
        String username = uniqueUsername();
        register(username, TEST_PASSWORD, "Learner");
        Callable<Integer> guess = () -> loginRequest(username, "wrong password").andReturn().getResponse().getStatus();

        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(12)) {
            for (int i = 0; i < 12; i++) {
                results.add(pool.submit(guess));
            }
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        // Only five password checks may run; the rest are refused before BCrypt, however the requests interleave.
        assertThat(statuses).filteredOn(code -> code == 401).hasSize(5);
        assertThat(statuses).filteredOn(code -> code == 429).hasSize(7);
    }

    @Test
    void logoutRevokesOnlyThatTokenAndIsIdempotent() throws Exception {
        String username = uniqueUsername();
        String kept = register(username, TEST_PASSWORD, "Learner").get("token").asString();
        String revoked = json(loginRequest(username, TEST_PASSWORD)).get("token").asString();

        mockMvc.perform(withToken(revoked, post("/api/auth/logout"))).andExpect(status().isNoContent());
        mockMvc.perform(withToken(revoked, get("/api/profile")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(withToken(kept, get("/api/profile"))).andExpect(status().isOk());

        mockMvc.perform(withToken(revoked, post("/api/auth/logout"))).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Basic abc"))
                .andExpect(status().isNoContent());
    }

    @Test
    void accountsCannotSeeEachOthersData() throws Exception {
        long owner = createProfile();
        long other = createProfile();
        long quizId = generateQuiz(owner, 1, "EASY", 3).get("id").asLong();

        mockMvc.perform(as(other, get("/api/quizzes/" + quizId))).andExpect(status().isNotFound());
        mockMvc.perform(as(owner, get("/api/quizzes/" + quizId))).andExpect(status().isOk());
    }

    @Test
    void healthAndApiDocsArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    private ResultActions registerRequest(String username, String password, String displayName) throws Exception {
        String body = jsonMapper.writeValueAsString(
                Map.of("username", username, "password", password, "displayName", displayName));
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions loginRequest(String username, String password) throws Exception {
        String body = jsonMapper.writeValueAsString(Map.of("username", username, "password", password));
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
