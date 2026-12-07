package com.futuremedia.repositories;

import com.futuremedia.models.ConferenceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConferenceRequestRepository extends JpaRepository<ConferenceRequest, Long> {
    List<ConferenceRequest> findAllByOrderByCreatedAtDesc();
    List<ConferenceRequest> findByTypeOrderByCreatedAtDesc(String type);
}
