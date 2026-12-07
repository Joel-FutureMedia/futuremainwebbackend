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

    private record Rule(String prefix, String... permissions) {}

    private static final List<Rule> RULES = List.of(
            new Rule("/api/testimonials", "home.testimonials"),
            new Rule("/api/offer-enquiries", "advertise.enquiries"),
            new Rule("/api/offers", "advertise.offers", "brands.catalog"),
            new Rule("/api/conference/requests", "conferences.requests"),
            new Rule("/api/conference", "conferences.content"),
            new Rule("/api/insights", "insights.content"),
            new Rule("/api/media-audit", "insights.audits"),
            new Rule("/api/news", "news.manage"),
            new Rule("/api/gallery-categories", "gallery.manage"),
            new Rule("/api/gallery", "gallery.manage"),
            new Rule("/api/vacancies", "vacancies.manage"),
            new Rule("/api/applications", "applications.jobs"),
            new Rule("/api/contact", "contacts.inbox"),
            new Rule("/api/subscriptions", "newsletter.manage"),
            new Rule("/api/leads", "leads.manage"),
            new Rule("/api/gated-documents", "documents.manage"),
            new Rule("/api/freelancer-applications", "applications.freelancers"),
            new Rule("/api/freelancers", "freelancers.manage"),
            new Rule("/api/shopbeat", "shopbeat.manage"),
            new Rule("/api/events", "events.manage"),
            new Rule("/api/banners", "banners.manage"),
            new Rule("/api/email-templates", "email.manage"),
            new Rule("/api/email-campaigns", "email.manage"),
            new Rule("/api/sales", "catalog.manage"),
            new Rule("/api/services", "catalog.manage"),
            new Rule("/api/brands", "brands.catalog")
    );

    @Autowired
    private UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (isOpen(request.getMethod(), path)) {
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
        String[] required = required(path);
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

    private String[] required(String path) {
        String[] match = null;
        int length = -1;
        for (Rule rule : RULES) {
            if (path.startsWith(rule.prefix()) && rule.prefix().length() > length) {
                match = rule.permissions();
                length = rule.prefix().length();
            }
        }
        return match;
    }
}
