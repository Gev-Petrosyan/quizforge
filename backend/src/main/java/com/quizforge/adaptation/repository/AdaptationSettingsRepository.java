package com.quizforge.adaptation.repository;

import com.quizforge.adaptation.model.AdaptationSettings;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AdaptationSettingsRepository extends JpaRepository<AdaptationSettings, Long> {

    Optional<AdaptationSettings> findByProfileId(long profileId);

    /** SELECT ... FOR UPDATE: serializes all adaptation writes of one profile. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AdaptationSettings s where s.profileId = :profileId")
    Optional<AdaptationSettings> findByProfileIdForUpdate(long profileId);
}
