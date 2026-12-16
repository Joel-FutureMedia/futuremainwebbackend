package com.futuremedia.controllers;

import com.futuremedia.models.ApiResponse;
import com.futuremedia.models.User;
import com.futuremedia.services.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, Object>>> login(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String password = body.get("password");
        Map<String, Object> data = authService.login(email, password);
        return ResponseEntity.ok(ApiResponse.ok("PIN sent", data));
    }

    @PostMapping("/verify-pin")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyPin(@RequestBody Map<String, String> body) {
        Map<String, Object> data = authService.verifyPin(body.get("challengeId"), body.get("pin"));
        return ResponseEntity.ok(ApiResponse.ok("Login successful", data));
    }

    @PostMapping("/resend-pin")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resendPin(@RequestBody Map<String, String> body) {
        Map<String, Object> data = authService.resendPin(body.get("challengeId"));
        return ResponseEntity.ok(ApiResponse.ok("PIN resent", data));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resetPassword(@RequestBody Map<String, String> body) {
        Map<String, Object> data = authService.resetPassword(
                body.get("token"),
                body.get("password"),
                body.get("confirmPassword")
        );
        return ResponseEntity.ok(ApiResponse.ok("Password updated", data));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<?>> refresh(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getPrincipal() == null
                || "anonymousUser".equals(String.valueOf(authentication.getPrincipal()))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("Please sign in again."));
        }
        User user = authService.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Session refreshed", authService.refreshSession(user)));
    }
}
