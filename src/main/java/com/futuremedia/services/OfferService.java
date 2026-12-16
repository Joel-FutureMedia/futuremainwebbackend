package com.futuremedia.services;

import com.futuremedia.models.*;
import com.futuremedia.repositories.OfferCategoryRepository;
import com.futuremedia.repositories.OfferEnquiryRepository;
import com.futuremedia.repositories.OfferRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
@Transactional
public class OfferService {

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private OfferCategoryRepository offerCategoryRepository;

    @Autowired
    private OfferEnquiryRepository offerEnquiryRepository;

    @Autowired
    private FileStorageService fileStorageService;

    public List<OfferCategory> categories() {
        return offerCategoryRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public OfferCategory saveCategory(Long id, String slug, String label, Integer sortOrder) {
        if (label == null || label.isBlank()) {
            throw new BadRequestException("Category name is required");
        }
        OfferCategory category = id == null ? new OfferCategory() : offerCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Offer category not found"));
        String cleanSlug = (slug == null || slug.isBlank() ? label : slug).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        offerCategoryRepository.findBySlug(cleanSlug).ifPresent(existing -> {
            if (!existing.getId().equals(category.getId())) {
                throw new BadRequestException("That category already exists");
            }
        });
        category.setSlug(cleanSlug);
        category.setLabel(label.trim());
        if (sortOrder != null) {
            category.setSortOrder(sortOrder);
        }
        return offerCategoryRepository.save(category);
    }

    public void deleteCategory(Long id) {
        if (offerRepository.countByCategoryId(id) > 0) {
            throw new BadRequestException("Move or delete the offers in this category first");
        }
        if (!offerCategoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Offer category not found");
        }
        offerCategoryRepository.deleteById(id);
    }

    public List<Offer> all() {
        return offerRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public Offer save(Long id, Map<String, String> fields, MultipartFile image) {
        String title = fields.get("title");
        String brandName = fields.get("brandName");
        if (title == null || title.isBlank() || brandName == null || brandName.isBlank()) {
            throw new BadRequestException("Title and brand are required");
        }
        Offer offer = id == null ? new Offer() : offerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found"));
        Long categoryId = parseLong(fields.get("categoryId"), "category");
        if (categoryId == null) {
            throw new BadRequestException("Category is required");
        }
        offer.setCategory(offerCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer category not found")));
        offer.setTitle(title.trim());
        offer.setBrandName(brandName.trim());
        offer.setBrandKey(blank(fields.get("brandKey"), slug(brandName)));
        offer.setSubtitle(blank(fields.get("subtitle"), ""));
        offer.setDescription(blank(fields.get("description"), ""));
        offer.setWhenText(blank(fields.get("whenText"), ""));
        offer.setWithHost(blank(fields.get("withHost"), ""));
        offer.setBenefits(blank(fields.get("benefits"), ""));
        offer.setPrime(blank(fields.get("prime"), ""));
        offer.setFit("contain".equalsIgnoreCase(fields.get("fit")) ? "contain" : "cover");
        offer.setPublished(!"false".equalsIgnoreCase(fields.get("published")));
        Integer sortOrder = parseInteger(fields.get("sortOrder"), "sort order");
        if (sortOrder != null) {
            offer.setSortOrder(sortOrder);
        }
        String slug = fields.get("slug");
        if (slug == null || slug.isBlank() || "undefined".equalsIgnoreCase(slug) || "null".equalsIgnoreCase(slug)) {
            slug = offer.getBrandKey() + "-" + slug(title);
        }
        slug = uniqueSlug(slug, offer.getId());
        offer.setSlug(slug);
        if (image != null && !image.isEmpty()) {
            if (offer.getImageUrl() != null) {
                fileStorageService.deleteFile(offer.getImageUrl());
            }
            // Crop/fit every offer cover to 1920×1080 (16:9).
            offer.setImageUrl(fileStorageService.storeCoverImage1920(image, "offers"));
        }
        if (offer.getImageUrl() == null || offer.getImageUrl().isBlank()) {
            throw new BadRequestException("An image is required");
        }
        return offerRepository.save(offer);
    }

    public void delete(Long id) {
        Offer offer = offerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Offer not found"));
        fileStorageService.deleteFile(offer.getImageUrl());
        offerRepository.delete(offer);
    }

    public Map<String, Object> publicCatalog() {
        List<Offer> offers = offerRepository.findByPublishedTrueOrderBySortOrderAscIdAsc();
        List<Map<String, Object>> categories = new ArrayList<>();
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("id", "all");
        all.put("label", "All offers");
        categories.add(all);
        for (OfferCategory category : categories()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", category.getSlug());
            row.put("label", category.getLabel());
            categories.add(row);
        }
        Map<String, Map<String, Object>> brands = new LinkedHashMap<>();
        List<Map<String, Object>> cards = new ArrayList<>();
        for (Offer offer : offers) {
            cards.add(card(offer));
            if ("broadcast".equals(offer.getCategory().getSlug()) && offer.getBrandKey() != null) {
                brands.computeIfAbsent(offer.getBrandKey(), key -> {
                    Map<String, Object> brand = new LinkedHashMap<>();
                    brand.put("id", offer.getBrandKey());
                    brand.put("name", offer.getBrandName());
                    brand.put("logo", offer.getBrandLogoUrl());
                    return brand;
                });
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("categories", categories);
        payload.put("brands", new ArrayList<>(brands.values()));
        payload.put("offers", cards);
        return payload;
    }

    public List<OfferEnquiry> enquiries() {
        return offerEnquiryRepository.findAllByOrderByCreatedAtDesc();
    }

    public OfferEnquiry enquire(Map<String, String> body) {
        String name = body.get("name");
        String email = body.get("email");
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new BadRequestException("Name and email are required");
        }
        OfferEnquiry enquiry = new OfferEnquiry();
        enquiry.setName(name.trim());
        enquiry.setEmail(email.trim());
        enquiry.setPhone(blank(body.get("phone"), ""));
        enquiry.setCompany(blank(body.get("company"), ""));
        String offerKey = body.get("offerId");
        if (offerKey != null && !offerKey.isBlank()) {
            Offer offer = offerRepository.findBySlug(offerKey).orElse(null);
            if (offer == null) {
                try {
                    offer = offerRepository.findById(Long.valueOf(offerKey)).orElse(null);
                } catch (NumberFormatException ignored) {
                    offer = null;
                }
            }
            if (offer != null) {
                enquiry.setOfferId(offer.getId());
                enquiry.setOfferTitle(offer.getTitle());
                enquiry.setBrandName(offer.getBrandName());
                enquiry.setCategory(offer.getCategory().getLabel());
            }
        }
        if (enquiry.getOfferTitle() == null) {
            enquiry.setOfferTitle(blank(body.get("offerTitle"), "Offer"));
            enquiry.setBrandName(blank(body.get("brandName"), ""));
            enquiry.setCategory(blank(body.get("category"), ""));
        }
        return offerEnquiryRepository.save(enquiry);
    }

    public void deleteEnquiry(Long id) {
        offerEnquiryRepository.deleteById(id);
    }

    private Map<String, Object> card(Offer offer) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", offer.getSlug());
        row.put("category", offer.getCategory().getSlug());
        row.put("brandId", offer.getBrandKey());
        row.put("brand", offer.getBrandName());
        row.put("title", offer.getTitle());
        row.put("subtitle", offer.getSubtitle());
        row.put("image", offer.getImageUrl());
        row.put("fit", offer.getFit() == null ? "cover" : offer.getFit());
        row.put("when", offer.getWhenText());
        row.put("withHost", offer.getWithHost());
        row.put("desc", offer.getDescription());
        row.put("benefits", splitBenefits(offer.getBenefits()));
        row.put("prime", offer.getPrime());
        return row;
    }

    private List<String> splitBenefits(String benefits) {
        if (benefits == null || benefits.isBlank()) {
            return List.of();
        }
        return Arrays.stream(benefits.split("\\r?\\n")).map(String::trim).filter(line -> !line.isEmpty()).toList();
    }

    private String uniqueSlug(String base, Long currentId) {
        String slug = base;
        int n = 2;
        while (true) {
            Optional<Offer> existing = offerRepository.findBySlug(slug);
            if (existing.isEmpty() || existing.get().getId().equals(currentId)) {
                return slug;
            }
            slug = base + "-" + n++;
        }
    }

    private String slug(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private String blank(String value, String fallback) {
        return value == null ? fallback : value.trim();
    }

    private Long parseLong(String value, String label) {
        if (value == null || value.isBlank() || "undefined".equalsIgnoreCase(value) || "null".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid " + label + " value");
        }
    }

    private Integer parseInteger(String value, String label) {
        if (value == null || value.isBlank() || "undefined".equalsIgnoreCase(value) || "null".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid " + label + " value");
        }
    }
}
