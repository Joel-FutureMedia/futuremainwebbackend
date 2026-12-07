package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.ConferenceHighlight;
import com.futuremedia.models.ConferenceRequest;
import com.futuremedia.models.ConferenceSettings;
import com.futuremedia.services.ConferenceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/conference")
public class ConferenceController {

    @Autowired
    private ConferenceService conferenceService;

    @GetMapping("/public")
    public ResponseEntity<ApiResponse<Map<String, Object>>> page() {
        return ResponseEntity.ok(ApiResponse.ok("Conference", conferenceService.publicPage()));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<ConferenceSettings>> settings() {
        return ResponseEntity.ok(ApiResponse.ok("Conference page", conferenceService.settings()));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<ConferenceSettings>> saveSettings(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Conference page saved", conferenceService.saveSettings(
                body.get("title"), body.get("subtitle"), body.get("description"), body.get("ticketUrl"))));
    }

    @GetMapping("/highlights")
    public ResponseEntity<ApiResponse<List<ConferenceHighlight>>> highlights() {
        return ResponseEntity.ok(ApiResponse.ok("Highlights", conferenceService.highlights()));
    }

    @PostMapping(value = "/highlights", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ConferenceHighlight>> createHighlight(
            @RequestParam String title,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String summary,
            @RequestParam(required = false) String linkUrl,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(defaultValue = "true") boolean active,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(ApiResponse.ok("Highlight saved",
                conferenceService.saveHighlight(null, title, tag, summary, linkUrl, sortOrder, active, image)));
    }

    @PutMapping(value = "/highlights/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ConferenceHighlight>> updateHighlight(
            @PathVariable Long id,
            @RequestParam String title,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String summary,
            @RequestParam(required = false) String linkUrl,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(required = false) Boolean active,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(ApiResponse.ok("Highlight updated",
                conferenceService.saveHighlight(id, title, tag, summary, linkUrl, sortOrder, active, image)));
    }

    @DeleteMapping("/highlights/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteHighlight(@PathVariable Long id) {
        conferenceService.deleteHighlight(id);
        return ResponseEntity.ok(ApiResponse.ok("Highlight deleted"));
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<ConferenceRequest>> submit(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Request received", conferenceService.submit(body)));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<List<ConferenceRequest>>> requests(@RequestParam(required = false) String type) {
        return ResponseEntity.ok(ApiResponse.ok("Conference requests", conferenceService.requests(type)));
    }

    @DeleteMapping("/requests/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteRequest(@PathVariable Long id) {
        conferenceService.deleteRequest(id);
        return ResponseEntity.ok(ApiResponse.ok("Request deleted"));
    }
}
