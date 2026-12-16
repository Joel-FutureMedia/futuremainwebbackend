package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.Offer;
import com.futuremedia.models.OfferCategory;
import com.futuremedia.models.OfferEnquiry;
import com.futuremedia.services.OfferService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class OfferController {

    @Autowired
    private OfferService offerService;

    @GetMapping("/api/offers/public")
    public ResponseEntity<ApiResponse<Map<String, Object>>> catalog() {
        return ResponseEntity.ok(ApiResponse.ok("Offers", offerService.publicCatalog()));
    }

    @GetMapping("/api/offers")
    public ResponseEntity<ApiResponse<List<Offer>>> all() {
        return ResponseEntity.ok(ApiResponse.ok("Offers", offerService.all()));
    }

    @GetMapping("/api/offers/categories")
    public ResponseEntity<ApiResponse<List<OfferCategory>>> categories() {
        return ResponseEntity.ok(ApiResponse.ok("Offer categories", offerService.categories()));
    }

    @PostMapping("/api/offers/categories")
    public ResponseEntity<ApiResponse<OfferCategory>> createCategory(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Category saved", offerService.saveCategory(
                null, text(body.get("slug")), text(body.get("label")), integer(body.get("sortOrder")))));
    }

    @PutMapping("/api/offers/categories/{id}")
    public ResponseEntity<ApiResponse<OfferCategory>> updateCategory(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Category updated", offerService.saveCategory(
                id, text(body.get("slug")), text(body.get("label")), integer(body.get("sortOrder")))));
    }

    @DeleteMapping("/api/offers/categories/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteCategory(@PathVariable Long id) {
        offerService.deleteCategory(id);
        return ResponseEntity.ok(ApiResponse.ok("Category deleted"));
    }

    @PostMapping(value = "/api/offers", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Offer>> create(
            @RequestParam String title,
            @RequestParam String brandName,
            @RequestParam(required = false) String brandKey,
            @RequestParam String categoryId,
            @RequestParam(required = false) String subtitle,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String whenText,
            @RequestParam(required = false) String withHost,
            @RequestParam(required = false) String benefits,
            @RequestParam(required = false) String prime,
            @RequestParam(required = false) String fit,
            @RequestParam(required = false) String published,
            @RequestParam(required = false) String sortOrder,
            @RequestParam(required = false) String slug,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(ApiResponse.ok("Offer saved", offerService.save(null, fields(
                title, brandName, brandKey, categoryId, subtitle, description, whenText, withHost, benefits, prime, fit, published, sortOrder, slug), image)));
    }

    @PutMapping(value = "/api/offers/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Offer>> update(
            @PathVariable String id,
            @RequestParam String title,
            @RequestParam String brandName,
            @RequestParam(required = false) String brandKey,
            @RequestParam String categoryId,
            @RequestParam(required = false) String subtitle,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String whenText,
            @RequestParam(required = false) String withHost,
            @RequestParam(required = false) String benefits,
            @RequestParam(required = false) String prime,
            @RequestParam(required = false) String fit,
            @RequestParam(required = false) String published,
            @RequestParam(required = false) String sortOrder,
            @RequestParam(required = false) String slug,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        // Missing/invalid ids (e.g. cached admin JS calling /api/offers/undefined) create a new offer.
        // The database still assigns the real id automatically.
        Long offerId = tryParseId(id);
        Map<String, String> payload = fields(
                title, brandName, brandKey, categoryId, subtitle, description, whenText, withHost, benefits, prime, fit, published, sortOrder, slug);
        if (offerId == null) {
            return ResponseEntity.ok(ApiResponse.ok("Offer saved", offerService.save(null, payload, image)));
        }
        return ResponseEntity.ok(ApiResponse.ok("Offer updated", offerService.save(offerId, payload, image)));
    }

    private Map<String, String> fields(String title, String brandName, String brandKey, String categoryId, String subtitle,
                                       String description, String whenText, String withHost, String benefits, String prime,
                                       String fit, String published, String sortOrder, String slug) {
        Map<String, String> fields = new java.util.LinkedHashMap<>();
        fields.put("title", title);
        fields.put("brandName", brandName);
        fields.put("brandKey", brandKey);
        fields.put("categoryId", categoryId);
        fields.put("subtitle", subtitle);
        fields.put("description", description);
        fields.put("whenText", whenText);
        fields.put("withHost", withHost);
        fields.put("benefits", benefits);
        fields.put("prime", prime);
        fields.put("fit", fit);
        fields.put("published", published);
        fields.put("sortOrder", sortOrder);
        fields.put("slug", slug);
        return fields;
    }

    @DeleteMapping("/api/offers/{id}")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable String id) {
        offerService.delete(parseId(id));
        return ResponseEntity.ok(ApiResponse.ok("Offer deleted"));
    }

    @PostMapping("/api/offer-enquiries")
    public ResponseEntity<ApiResponse<OfferEnquiry>> enquire(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Enquiry received", offerService.enquire(body)));
    }

    @GetMapping("/api/offer-enquiries")
    public ResponseEntity<ApiResponse<List<OfferEnquiry>>> enquiries() {
        return ResponseEntity.ok(ApiResponse.ok("Offer enquiries", offerService.enquiries()));
    }

    @DeleteMapping("/api/offer-enquiries/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteEnquiry(@PathVariable Long id) {
        offerService.deleteEnquiry(id);
        return ResponseEntity.ok(ApiResponse.ok("Enquiry deleted"));
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private Integer integer(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return Integer.valueOf(value.toString());
    }

    private Long parseId(String id) {
        Long value = tryParseId(id);
        if (value == null) {
            throw new com.futuremedia.models.BadRequestException("Offer id is missing");
        }
        return value;
    }

    private Long tryParseId(String id) {
        if (id == null || id.isBlank() || "undefined".equalsIgnoreCase(id) || "null".equalsIgnoreCase(id)) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
