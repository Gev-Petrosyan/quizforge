package com.quizforge.profile.web;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ProfileWebConfig implements WebMvcConfigurer {

    private final CurrentProfileArgumentResolver currentProfileArgumentResolver;

    public ProfileWebConfig(CurrentProfileArgumentResolver currentProfileArgumentResolver) {
        this.currentProfileArgumentResolver = currentProfileArgumentResolver;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentProfileArgumentResolver);
    }
}
