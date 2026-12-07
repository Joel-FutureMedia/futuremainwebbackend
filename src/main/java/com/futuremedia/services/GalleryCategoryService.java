package com.futuremedia.services;

import com.futuremedia.models.*;
import com.futuremedia.repositories.GalleryCategoryRepository;
import com.futuremedia.repositories.GalleryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class GalleryCategoryService {

    @Autowired
    private GalleryCategoryRepository galleryCategoryRepository;

    @Autowired
    private GalleryRepository galleryRepository;

    public List<GalleryCategory> all() {
        return galleryCategoryRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public GalleryCategory save(Long id, String name, String blurb, Integer sortOrder) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Category name is required");
        }
        GalleryCategory category = id == null ? new GalleryCategory() : galleryCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
        category.setName(name.trim());
        category.setBlurb(blurb == null ? "" : blurb.trim());
        if (sortOrder != null) {
            category.setSortOrder(sortOrder);
        }
        return galleryCategoryRepository.save(category);
    }

    public void delete(Long id) {
        GalleryCategory category = galleryCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
        if (!galleryRepository.findByCategoryIdOrderByCreatedDateAscIdAsc(id).isEmpty()) {
            throw new BadRequestException("Move or delete the photos in this category first");
        }
        galleryCategoryRepository.delete(category);
    }

    public List<Map<String, Object>> publicAlbums() {
        List<Map<String, Object>> albums = new ArrayList<>();
        for (GalleryCategory category : all()) {
            List<Gallery> images = galleryRepository.findByCategoryIdOrderByCreatedDateAscIdAsc(category.getId());
            if (images.isEmpty()) {
                continue;
            }
            List<Map<String, Object>> photos = new ArrayList<>();
            for (Gallery image : images) {
                Map<String, Object> photo = new LinkedHashMap<>();
                photo.put("id", image.getId());
                photo.put("src", image.getImagePath());
                photo.put("title", image.getTitle() == null || image.getTitle().isBlank() ? category.getName() : image.getTitle());
                photos.add(photo);
            }
            Map<String, Object> album = new LinkedHashMap<>();
            album.put("id", category.getId());
            album.put("title", category.getName());
            album.put("blurb", category.getBlurb());
            album.put("images", photos);
            albums.add(album);
        }
        return albums;
    }
}
