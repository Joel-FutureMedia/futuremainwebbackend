package com.futuremedia.services;

import com.futuremedia.models.BadRequestException;
import com.futuremedia.models.InsightMetric;
import com.futuremedia.models.InsightSettings;
import com.futuremedia.models.ResourceNotFoundException;
import com.futuremedia.repositories.InsightMetricRepository;
import com.futuremedia.repositories.InsightSettingsRepository;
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
public class InsightService {

    @Autowired
    private InsightSettingsRepository settingsRepository;

    @Autowired
    private InsightMetricRepository metricRepository;

    @Autowired
    private FileStorageService fileStorageService;

    public Map<String, Object> adminView() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("settings", settings());
        payload.put("metrics", metricRepository.findAllByOrderByKindAscSortOrderAscIdAsc());
        return payload;
    }

    public Map<String, Object> publicView() {
        InsightSettings settings = settings();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("landingTitle", settings.getLandingTitle());
        payload.put("landingTag", settings.getLandingTag());
        payload.put("landingBody", settings.getLandingBody());
        payload.put("period", settings.getPeriod());
        payload.put("audienceLabel", settings.getAudienceLabel());
        payload.put("engagementLabel", settings.getEngagementLabel());
        payload.put("playsLabel", settings.getPlaysLabel());
        payload.put("sourceLine", settings.getSourceLine());
        payload.put("metrics", metricRepository.findAllByOrderByKindAscSortOrderAscIdAsc());
        return payload;
    }

    public InsightSettings saveSettings(Map<String, String> body) {
        InsightSettings settings = settingsRepository.findAll().stream().findFirst().orElseGet(InsightSettings::new);
        settings.setLandingTitle(required(body.get("landingTitle"), "Title"));
        settings.setLandingTag(text(body.get("landingTag")));
        settings.setLandingBody(text(body.get("landingBody")));
        settings.setPeriod(text(body.get("period")));
        settings.setAudienceLabel(text(body.get("audienceLabel")));
        settings.setEngagementLabel(text(body.get("engagementLabel")));
        settings.setPlaysLabel(text(body.get("playsLabel")));
        settings.setSourceLine(text(body.get("sourceLine")));
        return settingsRepository.save(settings);
    }

    public InsightMetric saveMetric(Long id, String kind, String name, Long value, String color, Integer sortOrder, MultipartFile logo) {
        String cleanKind = kind == null ? "" : kind.trim().toUpperCase(Locale.ROOT);
        if (!List.of("AUDIENCE", "ENGAGEMENT", "PLAYS").contains(cleanKind)) {
            throw new BadRequestException("Choose Audience, Engagement or Media plays");
        }
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Station name is required");
        }
        InsightMetric metric = id == null ? new InsightMetric() : metricRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Statistic not found"));
        metric.setKind(cleanKind);
        metric.setName(name.trim());
        metric.setMetricValue(value == null ? 0 : value);
        metric.setColor(color == null || color.isBlank() ? "#0c1628" : color.trim());
        if (sortOrder != null) metric.setSortOrder(sortOrder);
        if (logo != null && !logo.isEmpty()) {
            if (metric.getLogoUrl() != null) fileStorageService.deleteFile(metric.getLogoUrl());
            metric.setLogoUrl(fileStorageService.storeImageOnly(logo, "insights"));
        }
        return metricRepository.save(metric);
    }

    public void deleteMetric(Long id) {
        InsightMetric metric = metricRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Statistic not found"));
        fileStorageService.deleteFile(metric.getLogoUrl());
        metricRepository.delete(metric);
    }

    private InsightSettings settings() {
        return settingsRepository.findAll().stream().findFirst().orElseGet(this::fallback);
    }

    private InsightSettings fallback() {
        InsightSettings settings = new InsightSettings();
        settings.setLandingTitle("How Namibia Listens and Watches");
        settings.setLandingTag("Your brand’s connection to more than 2+ million Namibians.");
        settings.setLandingBody("Radio remains Namibia’s first choice for media. Explore what Namibians listen to and watch, where each station and channel reaches, and which audiences tune in. Use these insights to choose the right mix of radio and television for your next campaign.");
        settings.setPeriod("Apr to Jun 2026");
        settings.setAudienceLabel("2.53M");
        settings.setEngagementLabel("2.46M");
        settings.setPlaysLabel("7.43M");
        settings.setSourceLine("Sources: MediaMetrics™ 2025, Google & Social Analytics, Jul to Sep 2026");
        return settings;
    }

    private String required(String value, String label) {
        if (value == null || value.isBlank()) throw new BadRequestException(label + " is required");
        return value.trim();
    }

    private String text(String value) {
        return value == null ? "" : value.trim();
    }
}
