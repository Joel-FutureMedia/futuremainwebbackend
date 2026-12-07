package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.BoxcastLiveStream;
import com.futuremedia.services.BoxcastService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/broadcasts")
public class BroadcastController {

    @Autowired
    private BoxcastService boxcastService;

    @GetMapping("/live")
    public ResponseEntity<ApiResponse<BoxcastLiveStream>> live() {
        BoxcastLiveStream stream = boxcastService.current();
        String message = stream.isLive() ? "One Africa is live" : stream.getMessage();
        return ResponseEntity.ok(ApiResponse.ok(message, stream));
    }
}
