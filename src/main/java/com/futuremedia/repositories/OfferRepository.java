package com.futuremedia.repositories;

import com.futuremedia.models.Offer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    Optional<Offer> findBySlug(String slug);
    List<Offer> findAllByOrderBySortOrderAscIdAsc();
    List<Offer> findByPublishedTrueOrderBySortOrderAscIdAsc();
    boolean existsBySlug(String slug);
    long countByCategoryId(Long categoryId);
}
