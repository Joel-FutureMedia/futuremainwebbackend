package com.futuremedia.services;

import com.futuremedia.models.*;
import com.futuremedia.repositories.ConferenceHighlightRepository;
import com.futuremedia.repositories.ConferenceRequestRepository;
import com.futuremedia.repositories.ConferenceSettingsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Transactional
public class ConferenceService {

    @Autowired
    private ConferenceSettingsRepository settingsRepository;

    @Autowired
    private ConferenceHighlightRepository highlightRepository;

    @Autowired
    private ConferenceRequestRepository requestRepository;

    @Autowired
    private FileStorageService fileStorageService;

    public ConferenceSettings settings() {
        return settingsRepository.findAll().stream().findFirst().orElseGet(this::defaults);
    }

    public ConferenceSettings saveSettings(String title, String subtitle, String description, String ticketUrl) {
        if (title == null || title.isBlank()) {
            throw new BadRequestException("Title is required");
        }
        ConferenceSettings settings = settingsRepository.findAll().stream().findFirst().orElseGet(ConferenceSettings::new);
        settings.setTitle(title.trim());
        settings.setSubtitle(subtitle == null ? "" : subtitle.trim());
        settings.setDescription(description == null ? "" : description.trim());
        settings.setTicketUrl(ticketUrl == null ? "" : ticketUrl.trim());
        return settingsRepository.save(settings);
    }

    public List<ConferenceHighlight> highlights() {
        return highlightRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public ConferenceHighlight saveHighlight(Long id, String title, String tag, String summary, String linkUrl,
                                             Integer sortOrder, Boolean active, MultipartFile image) {
        if (title == null || title.isBlank()) {
            throw new BadRequestException("Title is required");
        }
        ConferenceHighlight item = id == null ? new ConferenceHighlight() : highlightRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Highlight not found"));
        item.setTitle(title.trim());
        item.setTag(tag == null ? "Conference" : tag.trim());
        item.setSummary(summary == null ? "" : summary.trim());
        item.setLinkUrl(linkUrl == null || linkUrl.isBlank() ? "/contact.html" : linkUrl.trim());
        if (sortOrder != null) item.setSortOrder(sortOrder);
        if (active != null) item.setActive(active);
        if (image != null && !image.isEmpty()) {
            if (item.getImageUrl() != null) fileStorageService.deleteFile(item.getImageUrl());
            item.setImageUrl(fileStorageService.storeImageOnly(image, "conferences"));
        }
        if (item.getImageUrl() == null || item.getImageUrl().isBlank()) {
            throw new BadRequestException("An image is required");
        }
        return highlightRepository.save(item);
    }

    public void deleteHighlight(Long id) {
        ConferenceHighlight item = highlightRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Highlight not found"));
        fileStorageService.deleteFile(item.getImageUrl());
        highlightRepository.delete(item);
    }

    public Map<String, Object> publicPage() {
        ConferenceSettings settings = settings();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", settings.getTitle());
        payload.put("subtitle", settings.getSubtitle());
        payload.put("description", settings.getDescription());
        payload.put("ticketUrl", settings.getTicketUrl());
        payload.put("highlights", highlightRepository.findByActiveTrueOrderBySortOrderAscIdAsc());
        return payload;
    }

    public ConferenceRequest submit(Map<String, String> body) {
        String type = body.get("type") == null ? "" : body.get("type").trim().toUpperCase(Locale.ROOT);
        if (!List.of("TABLE", "HOST", "SPONSOR", "NEWSLETTER").contains(type)) {
            throw new BadRequestException("Choose a valid request type");
        }
        String name = body.get("name");
        String email = body.get("email");
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new BadRequestException("Name and email are required");
        }
        ConferenceRequest request = new ConferenceRequest();
        request.setType(type);
        request.setName(name.trim());
        request.setEmail(email.trim());
        request.setPhone(body.get("phone"));
        request.setCompany(body.get("company"));
        request.setMessage(body.get("message"));
        return requestRepository.save(request);
    }

    public List<ConferenceRequest> requests(String type) {
        if (type == null || type.isBlank() || "ALL".equalsIgnoreCase(type)) {
            return requestRepository.findAllByOrderByCreatedAtDesc();
        }
        return requestRepository.findByTypeOrderByCreatedAtDesc(type.trim().toUpperCase(Locale.ROOT));
    }

    public void deleteRequest(Long id) {
        requestRepository.deleteById(id);
    }

    private ConferenceSettings defaults() {
        ConferenceSettings settings = new ConferenceSettings();
        settings.setTitle("Where Namibia’s Business Community Meets");
        settings.setSubtitle("Join us for the PropertyNews NamProp Conference | 17 February 2027");
        settings.setDescription("Meet the people shaping Namibia’s property market. Hear from industry speakers, explore what’s changing in the sector and connect with people working and investing in property.");
        settings.setTicketUrl("/contact.html");
        return settings;
    }
}
