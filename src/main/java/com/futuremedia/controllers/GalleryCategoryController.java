package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.GalleryCategory;
import com.futuremedia.services.GalleryCategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/gallery")
public class GalleryCategoryController {

    @Autowired
    private GalleryCategoryService galleryCategoryService;

    @GetMapping("/public/albums")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> albums() {
        return ResponseEntity.ok(ApiResponse.ok("Gallery", galleryCategoryService.publicAlbums()));
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<GalleryCategory>>> categories() {
        return ResponseEntity.ok(ApiResponse.ok("Categories", galleryCategoryService.all()));
    }

    @PostMapping("/categories")
    public ResponseEntity<ApiResponse<GalleryCategory>> create(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Category created", galleryCategoryService.save(
                null, text(body.get("name")), text(body.get("blurb")), integer(body.get("sortOrder")))));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<GalleryCategory>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Category updated", galleryCategoryService.save(
                id, text(body.get("name")), text(body.get("blurb")), integer(body.get("sortOrder")))));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
        galleryCategoryService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Category deleted"));
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private Integer integer(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return Integer.valueOf(value.toString());
    }
}
