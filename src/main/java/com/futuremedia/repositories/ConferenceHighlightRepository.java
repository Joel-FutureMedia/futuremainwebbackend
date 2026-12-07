package com.futuremedia.repositories;

import com.futuremedia.models.ConferenceHighlight;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConferenceHighlightRepository extends JpaRepository<ConferenceHighlight, Long> {
    List<ConferenceHighlight> findAllByOrderBySortOrderAscIdAsc();
    List<ConferenceHighlight> findByActiveTrueOrderBySortOrderAscIdAsc();
}
