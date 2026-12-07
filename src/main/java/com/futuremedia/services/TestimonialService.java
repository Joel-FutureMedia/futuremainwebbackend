package com.futuremedia.services;

import com.futuremedia.models.BadRequestException;
import com.futuremedia.models.ResourceNotFoundException;
import com.futuremedia.models.Testimonial;
import com.futuremedia.repositories.TestimonialRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@Transactional
public class TestimonialService {

    @Autowired
    private TestimonialRepository testimonialRepository;

    @Autowired
    private FileStorageService fileStorageService;

    public List<Testimonial> all() {
        return testimonialRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public List<Testimonial> published() {
        return testimonialRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public Testimonial save(Long id, String name, String quote, Integer sortOrder, Boolean active, MultipartFile logo) {
        if (name == null || name.isBlank() || quote == null || quote.isBlank()) {
            throw new BadRequestException("Name and quote are required");
        }
        Testimonial item = id == null ? new Testimonial() : testimonialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Testimonial not found"));
        item.setName(name.trim());
        item.setQuote(quote.trim());
        if (sortOrder != null) {
            item.setSortOrder(sortOrder);
        }
        if (active != null) {
            item.setActive(active);
        }
        if (logo != null && !logo.isEmpty()) {
            if (item.getLogoUrl() != null) {
                fileStorageService.deleteFile(item.getLogoUrl());
            }
            item.setLogoUrl(fileStorageService.storeImageOnly(logo, "testimonials"));
        }
        if (id == null && (item.getLogoUrl() == null || item.getLogoUrl().isBlank())) {
            throw new BadRequestException("A logo is required");
        }
        return testimonialRepository.save(item);
    }

    public void delete(Long id) {
        Testimonial item = testimonialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Testimonial not found"));
        fileStorageService.deleteFile(item.getLogoUrl());
        testimonialRepository.delete(item);
    }
}
