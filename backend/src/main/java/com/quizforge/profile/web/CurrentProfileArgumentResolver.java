package com.quizforge.profile.web;

import com.quizforge.shared.error.UnauthenticatedException;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Supplies the signed-in profile to controller methods. The security filter chain authenticates the
 * bearer token and stores a {@link CurrentProfile} as the principal; this resolver only reads it.
 */
@Component
public class CurrentProfileArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentProfile.class.equals(parameter.getParameterType());
    }

    @Override
    public CurrentProfile resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentProfile profile) {
            return profile;
        }
        // Unreachable while the filter chain protects /api; kept so a misconfiguration fails closed.
        throw new UnauthenticatedException();
    }
}
