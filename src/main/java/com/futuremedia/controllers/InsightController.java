package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.InsightMetric;
import com.futuremedia.models.InsightSettings;
import com.futuremedia.services.InsightService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/insights")
public class InsightController {

    @Autowired
    private InsightService insightService;

    @GetMapping("/public")
    public ResponseEntity<ApiResponse<Map<String, Object>>> published() {
        return ResponseEntity.ok(ApiResponse.ok("Insights", insightService.publicView()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> admin() {
        return ResponseEntity.ok(ApiResponse.ok("Insights", insightService.adminView()));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<InsightSettings>> saveSettings(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Insights saved", insightService.saveSettings(body)));
    }

    @PostMapping(value = "/metrics", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<InsightMetric>> create(
            @RequestParam String kind,
            @RequestParam String name,
            @RequestParam(required = false) Long metricValue,
            @RequestParam(required = false) String color,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        return ResponseEntity.ok(ApiResponse.ok("Statistic saved",
                insightService.saveMetric(null, kind, name, metricValue, color, sortOrder, logo)));
    }

    @PutMapping(value = "/metrics/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<InsightMetric>> update(
            @PathVariable Long id,
            @RequestParam String kind,
            @RequestParam String name,
            @RequestParam(required = false) Long metricValue,
            @RequestParam(required = false) String color,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        return ResponseEntity.ok(ApiResponse.ok("Statistic updated",
                insightService.saveMetric(id, kind, name, metricValue, color, sortOrder, logo)));
    }

    @DeleteMapping("/metrics/{id}")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
        insightService.deleteMetric(id);
        return ResponseEntity.ok(ApiResponse.ok("Statistic deleted"));
    }
}
