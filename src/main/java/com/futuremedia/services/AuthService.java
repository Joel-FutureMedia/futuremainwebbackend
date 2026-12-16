package com.futuremedia.services;

import com.futuremedia.config.AccessCatalog;
import com.futuremedia.models.BadRequestException;
import com.futuremedia.models.LoginPinChallenge;
import com.futuremedia.models.PasswordResetToken;
import com.futuremedia.models.Role;
import com.futuremedia.models.UnauthorizedException;
import com.futuremedia.models.User;
import com.futuremedia.repositories.LoginPinChallengeRepository;
import com.futuremedia.repositories.PasswordResetTokenRepository;
import com.futuremedia.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private final SecureRandom random = new SecureRandom();

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @Autowired
    private LoginPinChallengeRepository loginPinChallengeRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    public Map<String, Object> login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new BadRequestException("Email and password are required");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email.trim().toLowerCase(), password)
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        User user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        if (!user.isEnabled()) {
            throw new UnauthorizedException("Your account has been disabled. Contact the Super Admin.");
        }

        return startPinChallenge(user);
    }

    @Transactional
    public Map<String, Object> startPinChallenge(User user) {
        loginPinChallengeRepository.findByUserIdAndUsedFalse(user.getId()).forEach(challenge -> {
            challenge.setUsed(true);
            loginPinChallengeRepository.save(challenge);
        });

        String pin = String.format("%06d", random.nextInt(1_000_000));
        LoginPinChallenge challenge = new LoginPinChallenge();
        challenge.setId(UUID.randomUUID().toString().replace("-", ""));
        challenge.setUserId(user.getId());
        challenge.setPinHash(passwordEncoder.encode(pin));
        challenge.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        challenge.setUsed(false);
        loginPinChallengeRepository.save(challenge);

        emailService.sendLoginPinEmail(user.getEmail(), user.getFullName(), pin);

        Map<String, Object> response = new HashMap<>();
        response.put("requiresPin", true);
        response.put("challengeId", challenge.getId());
        response.put("email", maskEmail(user.getEmail()));
        response.put("message", "We sent a 6-digit PIN to your email.");
        return response;
    }

    @Transactional
    public Map<String, Object> verifyPin(String challengeId, String pin) {
        if (challengeId == null || challengeId.isBlank() || pin == null || pin.isBlank()) {
            throw new BadRequestException("PIN and challenge are required");
        }

        LoginPinChallenge challenge = loginPinChallengeRepository.findById(challengeId.trim())
                .orElseThrow(() -> new UnauthorizedException("This login code is invalid or has expired."));

        if (challenge.isUsed() || challenge.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("This login code is invalid or has expired.");
        }

        if (!passwordEncoder.matches(pin.trim(), challenge.getPinHash())) {
            throw new UnauthorizedException("Incorrect PIN. Check your email and try again.");
        }

        challenge.setUsed(true);
        loginPinChallengeRepository.save(challenge);

        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() -> new UnauthorizedException("User not found"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Your account has been disabled. Contact the Super Admin.");
        }

        return issueSession(user);
    }

    @Transactional
    public Map<String, Object> resendPin(String challengeId) {
        if (challengeId == null || challengeId.isBlank()) {
            throw new BadRequestException("Challenge is required");
        }
        LoginPinChallenge existing = loginPinChallengeRepository.findById(challengeId.trim())
                .orElseThrow(() -> new UnauthorizedException("This login code is invalid or has expired."));
        if (existing.isUsed()) {
            throw new UnauthorizedException("This login code is invalid or has expired.");
        }
        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new UnauthorizedException("User not found"));
        existing.setUsed(true);
        loginPinChallengeRepository.save(existing);
        return startPinChallenge(user);
    }

    @Transactional
    public Map<String, Object> sendPasswordChangeEmail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new com.futuremedia.models.ResourceNotFoundException("User not found"));

        passwordResetTokenRepository.findByUserIdAndUsedFalse(user.getId()).forEach(token -> {
            token.setUsed(true);
            passwordResetTokenRepository.save(token);
        });

        PasswordResetToken token = new PasswordResetToken();
        token.setId(UUID.randomUUID().toString().replace("-", ""));
        token.setUserId(user.getId());
        token.setExpiresAt(LocalDateTime.now().plusHours(24));
        token.setUsed(false);
        passwordResetTokenRepository.save(token);

        String resetUrl = frontendUrl.replaceAll("/$", "") + "/admin.html#/reset-password?token=" + token.getId();
        emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), resetUrl);

        Map<String, Object> response = new HashMap<>();
        response.put("sent", true);
        response.put("email", maskEmail(user.getEmail()));
        return response;
    }

    @Transactional
    public Map<String, Object> resetPassword(String tokenValue, String password, String confirmPassword) {
        if (tokenValue == null || tokenValue.isBlank()) {
            throw new BadRequestException("Reset token is required");
        }
        if (password == null || password.isBlank() || confirmPassword == null || confirmPassword.isBlank()) {
            throw new BadRequestException("Password and confirmation are required");
        }
        if (!password.equals(confirmPassword)) {
            throw new BadRequestException("Passwords do not match");
        }
        if (password.length() < 6) {
            throw new BadRequestException("Password must be at least 6 characters");
        }

        PasswordResetToken token = passwordResetTokenRepository.findById(tokenValue.trim())
                .orElseThrow(() -> new BadRequestException("This password link is invalid or has expired."));
        if (token.isUsed() || token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This password link is invalid or has expired.");
        }

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new BadRequestException("User not found"));
        user.setPassword(passwordEncoder.encode(password));
        userRepository.save(user);

        token.setUsed(true);
        passwordResetTokenRepository.save(token);

        Map<String, Object> response = new HashMap<>();
        response.put("reset", true);
        response.put("email", maskEmail(user.getEmail()));
        response.put("message", "Password updated. You can sign in now.");
        return response;
    }

    public User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
    }

    public Map<String, Object> refreshSession(User user) {
        if (user == null || !user.isEnabled()) {
            throw new UnauthorizedException("Please sign in again.");
        }
        return issueSession(user);
    }

    private Map<String, Object> issueSession(User user) {
        UserDetails userDetails = customUserDetailsService.loadUserByUsername(user.getEmail());
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", user.getRole().name());
        claims.put("userId", user.getId());
        String token = jwtService.generateToken(claims, userDetails);

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("tokenType", "Bearer");
        response.put("id", user.getId());
        response.put("fullName", user.getFullName());
        response.put("email", user.getEmail());
        response.put("role", user.getRole().name());
        response.put("enabled", user.isEnabled());
        response.put("department", user.getDepartment() != null ? user.getDepartment().getName() : null);
        response.put("accessRole", user.getAccessRole() != null ? user.getAccessRole().getName() : null);
        if (user.getRole() == Role.SUPER_ADMIN) {
            response.put("permissions", AccessCatalog.ALL.stream().map(AccessCatalog.Item::key).toList());
        } else {
            response.put("permissions", user.getPermissions() == null ? List.of() : user.getPermissions());
        }
        return response;
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String domain = parts[1];
        String visible = name.length() <= 2 ? name.charAt(0) + "*" : name.substring(0, 2) + "***";
        return visible + "@" + domain;
    }
}
