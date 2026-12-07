package com.futuremedia.repositories;

import com.futuremedia.models.GalleryCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GalleryCategoryRepository extends JpaRepository<GalleryCategory, Long> {
    List<GalleryCategory> findAllByOrderBySortOrderAscIdAsc();
}
