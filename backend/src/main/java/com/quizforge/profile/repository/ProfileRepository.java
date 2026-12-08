package com.quizforge.profile.repository;

import com.quizforge.profile.model.Profile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    Optional<Profile> findByUsername(String username);

    boolean existsByUsername(String username);
}
