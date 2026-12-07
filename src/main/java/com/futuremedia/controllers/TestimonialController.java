package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.Testimonial;
import com.futuremedia.services.TestimonialService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/testimonials")
public class TestimonialController {

    @Autowired
    private TestimonialService testimonialService;

    @GetMapping("/public")
    public ResponseEntity<ApiResponse<List<Testimonial>>> published() {
        return ResponseEntity.ok(ApiResponse.ok("Testimonials", testimonialService.published()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Testimonial>>> all() {
        return ResponseEntity.ok(ApiResponse.ok("Testimonials", testimonialService.all()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Testimonial>> create(
            @RequestParam String name,
            @RequestParam String quote,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(defaultValue = "true") boolean active,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        return ResponseEntity.ok(ApiResponse.ok("Testimonial saved",
                testimonialService.save(null, name, quote, sortOrder, active, logo)));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Testimonial>> update(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam String quote,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(required = false) Boolean active,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        return ResponseEntity.ok(ApiResponse.ok("Testimonial updated",
                testimonialService.save(id, name, quote, sortOrder, active, logo)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
        testimonialService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Testimonial deleted"));
    }
}
