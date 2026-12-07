package com.futuremedia.repositories;

import com.futuremedia.models.InsightMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InsightMetricRepository extends JpaRepository<InsightMetric, Long> {
    List<InsightMetric> findAllByOrderByKindAscSortOrderAscIdAsc();
    List<InsightMetric> findByKindOrderBySortOrderAscIdAsc(String kind);
}
