package com.futuremedia.repositories;

import com.futuremedia.models.ConferenceSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConferenceSettingsRepository extends JpaRepository<ConferenceSettings, Long> {
}
