package com.futuremedia.repositories;

import com.futuremedia.models.OfferEnquiry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfferEnquiryRepository extends JpaRepository<OfferEnquiry, Long> {
    List<OfferEnquiry> findAllByOrderByCreatedAtDesc();
}
