package com.quizforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.adaptation.repository.AdaptationEventRepository;
import com.quizforge.adaptation.repository.TopicMasteryRepository;
import com.quizforge.adaptation.engine.AdaptationAlgorithm;
import com.quizforge.generation.InvalidGeneratedContentException;
import com.quizforge.generation.QuizGenerationException;
import com.quizforge.generation.demo.DemoQuizGenerationProvider;
import com.quizforge.support.IntegrationTest;
import java.net.SocketTimeoutException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Failure paths: provider outages, unusable AI output and a failure in the middle of attempt completion. */
class FailureHandlingIT extends IntegrationTest {

    private static final String GENERATE = "{\"topicId\": 1, \"difficulty\": \"EASY\", \"questionCount\": 3}";

    @MockitoSpyBean
    private DemoQuizGenerationProvider provider;
    @MockitoSpyBean
    private AdaptationAlgorithm algorithm;
    @Autowired
    private TopicMasteryRepository masteryRepository;
    @Autowired
    private AdaptationEventRepository eventRepository;

    @AfterEach
    void restoreRealBehaviour() {
        reset(provider, algorithm);
    }

    @Test
    void providerOutageReturnsServiceUnavailableWithoutLeakingDetails() throws Exception {
        long profile = createProfile();
        long quizzesBefore = quizRepository.count();
        doThrow(QuizGenerationException.unavailable(new SocketTimeoutException("read timed out after 90s")))
                .when(provider).generate(any());

        mockMvc.perform(as(profile, post("/api/quizzes/generate")).content(GENERATE))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("GENERATION_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("timed out"))));

        verify(provider, times(1)).generate(any());
        assertThat(quizRepository.count()).isEqualTo(quizzesBefore);
    }

    @Test
    void malformedOutputIsRetriedOnceThenReportedAsBadGateway() throws Exception {
        long profile = createProfile();
        doThrow(new InvalidGeneratedContentException(List.of("question 1 must have exactly 4 options but has 3")))
                .when(provider).generate(any());

        mockMvc.perform(as(profile, post("/api/quizzes/generate")).content(GENERATE))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("GENERATION_INVALID_OUTPUT"));

        verify(provider, times(2)).generate(any());
    }

    @Test
    void failureDuringAdaptationRollsBackTheWholeSubmission() throws Exception {
        long profile = createProfile();
        long quizId = generateQuiz(profile, 1, "EASY", 3).get("id").asLong();
        long attemptId = startAttempt(profile, quizId);
        // Fails after the attempt row and the settings row are locked, in the middle of the submit transaction.
        doThrow(new IllegalStateException("simulated failure")).when(algorithm).updateMastery(any(), any(), any());

        submit(profile, attemptId, answerKey(quizId, true))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred. Please try again."));

        mockMvc.perform(as(profile, get("/api/attempts/" + attemptId)))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        assertThat(masteryRepository.findAllByProfileId(profile)).isEmpty();
        assertThat(eventRepository.countByProfileId(profile)).isZero();

        // Once the fault is gone the same attempt can be submitted normally.
        reset(algorithm);
        submit(profile, attemptId, answerKey(quizId, true)).andExpect(status().isOk());
    }
}
