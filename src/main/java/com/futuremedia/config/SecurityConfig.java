package com.futuremedia.config;

import com.futuremedia.services.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private AccessPermissionFilter accessPermissionFilter;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Please sign in again."))
                        .accessDeniedHandler((request, response, accessDeniedException) -> writeJson(response, HttpServletResponse.SC_FORBIDDEN, "You do not have access to this."))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Public auth
                        .requestMatchers("/api/auth/**").permitAll()

                        // Public content (exact /public plus nested /public/**)
                        .requestMatchers(HttpMethod.GET,
                                "/api/news/public", "/api/news/public/**",
                                "/api/events/public", "/api/events/public/**",
                                "/api/gallery/public", "/api/gallery/public/**",
                                "/api/vacancies/public", "/api/vacancies/public/**",
                                "/api/freelancers/public", "/api/freelancers/public/**",
                                "/api/banners/public", "/api/banners/public/**"
                        ).permitAll()

                        // Public forms
                        .requestMatchers(HttpMethod.POST, "/api/applications/apply").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/freelancer-applications/apply").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/contact").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/subscriptions").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/media-audit").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/shopbeat/demo").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/leads").permitAll()
                        .requestMatchers(new AntPathRequestMatcher("/api/gated-documents/*/request", "POST")).permitAll()

                        // Public dropdowns
                        .requestMatchers(HttpMethod.GET, "/api/brands/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/sales/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/services/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/shopbeat/feelings/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/leads/sources/public").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/gated-documents/public", "/api/gated-documents/public/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/gated-documents/download/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/broadcasts/live").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/testimonials/public",
                                "/api/offers/public",
                                "/api/conference/public",
                                "/api/insights/public"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/offer-enquiries").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/conference/requests").permitAll()

                        // Static uploads & swagger
                        .requestMatchers("/uploads/**").permitAll()
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/api-docs/**"
                        ).permitAll()

                        // User and access management — SUPER_ADMIN only
                        .requestMatchers("/api/users/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/access/**").hasRole("SUPER_ADMIN")

                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(accessPermissionFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public FilterRegistrationBean<AccessPermissionFilter> accessPermissionFilterRegistration(AccessPermissionFilter filter) {
        FilterRegistrationBean<AccessPermissionFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of(
                "https://viewsite.simplyfound.com.na",
                "https://futuremediaweb.simplyfound.com.na",
                "https://finalview.simplyfound.com.na",
                "https://futuremedia.fulcrum.com.na",
                "https://*.fulcrum.com.na",
                "https://futuremedia.com.na",
                "https://www.futuremedia.com.na",
                "https://test.futuremedia.com.na",
                "http://futuremedia.com.na",
                "http://www.futuremedia.com.na",
                "http://test.futuremedia.com.na",
                "http://localhost:*",
                "http://127.0.0.1:*"
        ));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> siteCorsFilter() {
        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                String origin = request.getHeader("Origin");
                if (allowedSite(origin)) {
                    response.setHeader("Access-Control-Allow-Origin", origin);
                    response.setHeader("Vary", "Origin");
                    response.setHeader("Access-Control-Allow-Credentials", "true");
                    response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, PATCH, OPTIONS");
                    String requested = request.getHeader("Access-Control-Request-Headers");
                    response.setHeader("Access-Control-Allow-Headers", requested == null || requested.isBlank() ? "*" : requested);
                    response.setHeader("Access-Control-Max-Age", "3600");
                    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
                        response.setStatus(HttpServletResponse.SC_OK);
                        return;
                    }
                }
                chain.doFilter(request, response);
            }
        });
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(customUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private static boolean allowedSite(String origin) {
        if (origin == null) return false;
        return origin.equals("https://futuremedia.fulcrum.com.na")
                || origin.endsWith(".fulcrum.com.na")
                || origin.equals("https://futuremedia.com.na")
                || origin.equals("http://futuremedia.com.na")
                || origin.endsWith(".futuremedia.com.na")
                || origin.startsWith("http://localhost")
                || origin.startsWith("http://127.0.0.1");
    }

    private static void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        String safe = message.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"success\":false,\"message\":\"" + safe + "\"}");
    }
}
