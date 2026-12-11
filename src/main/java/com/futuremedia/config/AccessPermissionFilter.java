package com.futuremedia.config;

import com.futuremedia.models.Role;
import com.futuremedia.models.User;
import com.futuremedia.repositories.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Component
public class AccessPermissionFilter extends OncePerRequestFilter {

    private record Rule(String prefix, String methods, String... permissions) {}

    private static Rule allow(String prefix, String... permissions) {
        return new Rule(prefix, null, permissions);
    }

    private static Rule allowWhen(String method, String prefix, String... permissions) {
        return new Rule(prefix, method, permissions);
    }

    private static final List<Rule> RULES = List.of(
            allowWhen("GET", "/api/leads/sources", "catalog.manage", "leads.manage", "email.manage"),
            allow("/api/leads/sources", "catalog.manage"),
            allow("/api/testimonials", "home.testimonials"),
            allow("/api/offer-enquiries", "advertise.enquiries"),
            allow("/api/offers", "advertise.offers", "brands.catalog"),
            allow("/api/conference/requests", "conferences.requests"),
            allow("/api/conference", "conferences.content"),
            allow("/api/insights", "insights.content"),
            allow("/api/media-audit", "insights.audits"),
            allow("/api/news", "news.manage"),
            allow("/api/gallery-categories", "gallery.manage"),
            allow("/api/gallery", "gallery.manage"),
            allow("/api/vacancies", "vacancies.manage"),
            allow("/api/applications", "applications.jobs"),
            allow("/api/contact", "contacts.inbox"),
            allow("/api/subscriptions", "newsletter.manage"),
            allow("/api/leads", "leads.manage"),
            allow("/api/gated-documents", "documents.manage"),
            allow("/api/freelancer-applications", "applications.freelancers"),
            allow("/api/freelancers", "freelancers.manage"),
            allow("/api/shopbeat", "shopbeat.manage"),
            allow("/api/events", "events.manage"),
            allow("/api/banners", "banners.manage"),
            allow("/api/email-templates", "email.manage"),
            allow("/api/email-campaigns", "email.manage"),
            allow("/api/sales", "catalog.manage"),
            allow("/api/services", "catalog.manage"),
            allow("/api/brands", "brands.catalog")
    );

    @Autowired
    private UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth") || isOpen(request.getMethod(), path)) {
            filterChain.doFilter(request, response);
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getPrincipal() == null
                || "anonymousUser".equals(String.valueOf(auth.getPrincipal()))) {
            filterChain.doFilter(request, response);
            return;
        }
        boolean superAdmin = auth.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_SUPER_ADMIN".equals(authority.getAuthority()));
        if (superAdmin) {
            filterChain.doFilter(request, response);
            return;
        }
        String[] required = required(request.getMethod(), path);
        if (required == null) {
            filterChain.doFilter(request, response);
            return;
        }
        User user = userRepository.findByEmail(auth.getName()).orElse(null);
        if (user == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (user.getRole() == Role.SUPER_ADMIN) {
            filterChain.doFilter(request, response);
            return;
        }
        Set<String> held = user.getPermissions() == null ? Set.of() : user.getPermissions();
        for (String key : required) {
            if (held.contains(key)) {
                filterChain.doFilter(request, response);
                return;
            }
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"message\":\"You do not have access to this.\"}");
    }

    private boolean isOpen(String method, String path) {
        if (path.contains("/public")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && (
                "/api/offer-enquiries".equals(path)
                        || "/api/conference/requests".equals(path)
                        || "/api/contact".equals(path)
                        || "/api/subscriptions".equals(path)
                        || "/api/media-audit".equals(path)
                        || "/api/leads".equals(path)
                        || "/api/applications/apply".equals(path)
                        || "/api/freelancer-applications/apply".equals(path)
                        || "/api/shopbeat/demo".equals(path)
        )) {
            return true;
        }
        return "GET".equalsIgnoreCase(method) && path.startsWith("/api/gated-documents/download/");
    }

    private String[] required(String method, String path) {
        String[] match = null;
        int length = -1;
        boolean specific = false;
        String verb = method == null ? "" : method.toUpperCase();
        for (Rule rule : RULES) {
            if (!path.startsWith(rule.prefix())) {
                continue;
            }
            boolean methodSpecific = rule.methods() != null;
            if (methodSpecific && !rule.methods().contains(verb)) {
                continue;
            }
            int size = rule.prefix().length();
            if (size > length || (size == length && methodSpecific && !specific)) {
                match = rule.permissions();
                length = size;
                specific = methodSpecific;
            }
        }
        return match;
    }
}
