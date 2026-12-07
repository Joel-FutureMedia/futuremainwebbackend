package com.futuremedia.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.futuremedia.models.BoxcastLiveStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class BoxcastService {

    private static final Logger log = LoggerFactory.getLogger(BoxcastService.class);
    private static final long SUCCESS_TTL_MS = 15_000;
    private static final long FAILURE_TTL_MS = 5_000;

    private final RestClient http;
    private final String clientId;
    private final String clientSecret;
    private final String authUrl;
    private final String apiBase;
    private final String embedBase;

    private final Object tokenLock = new Object();
    private String accessToken;
    private long tokenExpiresAt;

    private final Object cacheLock = new Object();
    private BoxcastLiveStream cached;
    private long cacheFreshUntil;

    public BoxcastService(
            RestClient.Builder restClientBuilder,
            @Value("${boxcast.client-id:}") String clientId,
            @Value("${boxcast.client-secret:}") String clientSecret,
            @Value("${boxcast.auth-url:https://auth.boxcast.com/oauth2/token}") String authUrl,
            @Value("${boxcast.api-base:https://rest.boxcast.com}") String apiBase,
            @Value("${boxcast.embed-base:https://boxcast.tv/view-embed}") String embedBase
    ) {
        this.http = restClientBuilder.build();
        this.clientId = clientId == null ? "" : clientId.trim();
        this.clientSecret = clientSecret == null ? "" : clientSecret.trim();
        this.authUrl = trimTrailingSlash(authUrl);
        this.apiBase = trimTrailingSlash(apiBase);
        this.embedBase = trimTrailingSlash(embedBase);
    }

    public BoxcastLiveStream current() {
        long now = System.currentTimeMillis();
        BoxcastLiveStream snapshot = cached;
        if (snapshot != null && now < cacheFreshUntil) {
            return snapshot;
        }
        synchronized (cacheLock) {
            now = System.currentTimeMillis();
            if (cached != null && now < cacheFreshUntil) {
                return cached;
            }
            BoxcastLiveStream stream = load();
            cached = stream;
            cacheFreshUntil = System.currentTimeMillis()
                    + ("UNAVAILABLE".equals(stream.getStatus()) ? FAILURE_TTL_MS : SUCCESS_TTL_MS);
            return stream;
        }
    }

    private BoxcastLiveStream load() {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            return BoxcastLiveStream.unavailable("Live streaming is not configured.");
        }
        try {
            String accountChannel = text(get("/account", Map.of()), "channel_id");
            List<JsonNode> live = broadcasts("timeframe:current timeframe:preroll", "-starts_at");
            JsonNode onAir = first(live, "current");
            if (onAir == null) {
                onAir = first(live, "preroll");
            }
            if (onAir != null) {
                boolean starting = "preroll".equals(text(onAir, "timeframe"));
                return toStream(onAir, accountChannel, starting ? "STARTING" : "LIVE", true,
                        starting ? "One Africa is about to go live." : "One Africa is live.");
            }
            List<JsonNode> upcoming = broadcasts("timeframe:future", "starts_at");
            if (!upcoming.isEmpty()) {
                return toStream(upcoming.get(0), accountChannel, "UPCOMING", false,
                        "The next One Africa broadcast is coming up.");
            }
            List<JsonNode> recent = broadcasts("timeframe:past", "-starts_at");
            if (!recent.isEmpty()) {
                return toStream(recent.get(0), accountChannel, "REPLAY", false,
                        "One Africa is not live. Playing the latest broadcast.");
            }
            BoxcastLiveStream offline = BoxcastLiveStream.unavailable("One Africa is not live right now.");
            offline.setStatus("OFFLINE");
            offline.setChannelId(accountChannel);
            return offline;
        } catch (RestClientResponseException ex) {
            log.warn("BoxCast request failed with status {}", ex.getStatusCode().value());
            return BoxcastLiveStream.unavailable("The live stream could not be reached. Please try again.");
        } catch (RuntimeException ex) {
            log.warn("BoxCast request failed: {}", ex.getMessage());
            return BoxcastLiveStream.unavailable("The live stream could not be reached. Please try again.");
        }
    }

    private List<JsonNode> broadcasts(String query, String sort) {
        JsonNode body = get("/account/broadcasts", Map.of(
                "q", query,
                "l", "8",
                "s", sort
        ));
        List<JsonNode> list = new ArrayList<>();
        if (body != null && body.isArray()) {
            body.forEach(item -> {
                if (isPublic(item)) {
                    list.add(item);
                }
            });
        }
        return list;
    }

    private JsonNode get(String path, Map<String, String> query) {
        try {
            return exchange(path, query, accessToken());
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() != 401) {
                throw ex;
            }
            invalidateToken();
            return exchange(path, query, accessToken());
        }
    }

    private JsonNode exchange(String path, Map<String, String> query, String token) {
        return http.get()
                .uri(apiBase + path, uriBuilder -> {
                    query.forEach(uriBuilder::queryParam);
                    return uriBuilder.build();
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(JsonNode.class);
    }

    private String accessToken() {
        long now = System.currentTimeMillis();
        if (accessToken != null && now < tokenExpiresAt) {
            return accessToken;
        }
        synchronized (tokenLock) {
            now = System.currentTimeMillis();
            if (accessToken != null && now < tokenExpiresAt) {
                return accessToken;
            }
            String basic = java.util.Base64.getEncoder()
                    .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("scope", "owner");
            JsonNode body = http.post()
                    .uri(authUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            String token = text(body, "access_token");
            if (token.isBlank()) {
                throw new IllegalStateException("BoxCast did not return an access token");
            }
            long expiresIn = body == null ? 3600 : body.path("expires_in").asLong(3600);
            accessToken = token;
            tokenExpiresAt = System.currentTimeMillis() + Math.max(60, expiresIn - 120) * 1000L;
            return accessToken;
        }
    }

    private void invalidateToken() {
        synchronized (tokenLock) {
            accessToken = null;
            tokenExpiresAt = 0;
        }
    }

    private BoxcastLiveStream toStream(JsonNode broadcast, String accountChannel, String status, boolean live, String message) {
        String channelId = text(broadcast, "channel_id");
        if (channelId.isBlank()) {
            channelId = accountChannel == null ? "" : accountChannel;
        }
        BoxcastLiveStream stream = new BoxcastLiveStream();
        stream.setLive(live);
        stream.setStatus(status);
        stream.setMessage(message);
        stream.setBroadcastId(text(broadcast, "id"));
        stream.setChannelId(channelId);
        stream.setName(blankTo(text(broadcast, "name"), "One Africa"));
        stream.setDescription(text(broadcast, "description"));
        stream.setPreviewUrl(firstNonBlank(text(broadcast, "poster"), text(broadcast, "preview")));
        stream.setStartsAt(text(broadcast, "starts_at"));
        stream.setStopsAt(text(broadcast, "stops_at"));
        stream.setViewerUrl(text(broadcast, "viewer_url"));
        if (!channelId.isBlank()) {
            stream.setEmbedUrl(embedBase + "/" + UriUtils.encodePathSegment(channelId, StandardCharsets.UTF_8));
            stream.setPlayable(true);
        }
        return stream;
    }

    private static JsonNode first(List<JsonNode> items, String timeframe) {
        for (JsonNode item : items) {
            if (timeframe.equals(text(item, "timeframe"))) {
                return item;
            }
        }
        return null;
    }

    private static boolean isPublic(JsonNode node) {
        return node != null && node.hasNonNull("id") && !node.path("is_private").asBoolean(false);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            return "";
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        return value.asText("").trim();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String trimTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
