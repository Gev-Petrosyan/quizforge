package com.quizforge.profile.controller;

import com.quizforge.profile.dto.ProfileDtos.ProfileResponse;
import com.quizforge.profile.dto.ProfileDtos.UpdateProfileRequest;
import com.quizforge.profile.service.ProfileService;
import com.quizforge.profile.web.CurrentProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
@Tag(name = "Profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    @Operation(summary = "Current profile and learning preferences")
    public ProfileResponse getProfile(CurrentProfile profile) {
        return profileService.getProfile(profile.id());
    }

    @PutMapping
    @Operation(summary = "Update display name and learning preferences")
    public ProfileResponse updateProfile(CurrentProfile profile, @Valid @RequestBody UpdateProfileRequest request) {
        return profileService.updateProfile(profile.id(), request);
    }
}
