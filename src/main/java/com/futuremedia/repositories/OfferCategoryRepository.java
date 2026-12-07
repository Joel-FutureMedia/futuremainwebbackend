package com.futuremedia.repositories;

import com.futuremedia.models.OfferCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfferCategoryRepository extends JpaRepository<OfferCategory, Long> {
    Optional<OfferCategory> findBySlug(String slug);
    List<OfferCategory> findAllByOrderBySortOrderAscIdAsc();
}
