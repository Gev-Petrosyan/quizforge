package com.quizforge.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BearerTokensTest {

    @ParameterizedTest
    @ValueSource(strings = {"Bearer abc", "bearer abc", "BEARER   abc  "})
    void extractsTokenWhateverTheSchemeCase(String header) {
        assertThat(BearerTokens.extract(header)).contains("abc");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Bearer", "Bearer ", "Bearer    ", "Basic abc", "abc", "Bearerabc"})
    void ignoresHeadersWithoutBearerToken(String header) {
        assertThat(BearerTokens.extract(header)).isEmpty();
    }
}
