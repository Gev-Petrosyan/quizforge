package com.quizforge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizforge.auth.service.DemoAccountInitializer;
import com.quizforge.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "quizforge.auth.demo-password=" + DemoAccountIT.DEMO_PASSWORD)
class DemoAccountIT extends IntegrationTest {

    static final String DEMO_PASSWORD = "demo-password-1";

    @Autowired
    private DemoAccountInitializer demoAccountInitializer;

    @Test
    void theSeededProfileBecomesTheDemoAccountAndRerunsAreIdempotent() throws Exception {
        demoAccountInitializer.run(null);

        String body = jsonMapper.writeValueAsString(Map.of("username", "Demo", "password", DEMO_PASSWORD));
        String token = json(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.id").value(1))
                .andExpect(jsonPath("$.profile.username").value("demo")))
                .get("token").asString();

        mockMvc.perform(withToken(token, get("/api/adaptation"))).andExpect(status().isOk());
    }
}
