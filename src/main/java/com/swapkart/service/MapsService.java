package com.swapkart.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.swapkart.config.AppProperties;
import com.swapkart.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class MapsService {

    private static final String ROUTES_API_URL = "https://routes.googleapis.com/directions/v2:computeRoutes";

    private final AppProperties appProperties;
    private final RestClient restClient;

    public boolean isGoogleMapsConfigured() {
        return appProperties.getGoogle().isConfigured();
    }

    public boolean isGoogleRoutesConfigured() {
        return appProperties.getGoogle().isRoutesConfigured();
    }

    public String getGoogleMapsApiKey() {
        return appProperties.getGoogle().getMapsApiKey();
    }

    /**
     * Calculates road distance & duration via Google Routes API using the server-side
     * GOOGLE_ROUTES_API_KEY (or GOOGLE_MAPS_API_KEY fallback when unset),
     * and gracefully falls back to Haversine straight-line distance otherwise.
     */
    public RouteDistanceResult calculateRoute(double originLat, double originLon, double destLat, double destLon) {
        Double straightKm = GeoUtils.calculateDistanceKm(originLat, originLon, destLat, destLon);
        String routesKey = appProperties.getGoogle().getEffectiveRoutesApiKey();
        if (routesKey.isBlank()) {
            return new RouteDistanceResult(straightKm, null, null, "HAVERSINE",
                    "Google Routes API key not configured. Showing straight-line Haversine distance.");
        }
        try {
            Map<String, Object> body = Map.of(
                    "origin", Map.of("location", Map.of("latLng", Map.of("latitude", originLat, "longitude", originLon))),
                    "destination", Map.of("location", Map.of("latLng", Map.of("latitude", destLat, "longitude", destLon))),
                    "travelMode", "DRIVE",
                    "routingPreference", "TRAFFIC_UNAWARE"
            );
            JsonNode response = restClient.post()
                    .uri(ROUTES_API_URL)
                    .header("X-Goog-Api-Key", routesKey)
                    .header("X-Goog-FieldMask", "routes.distanceMeters,routes.duration")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (response != null && response.has("routes") && !response.get("routes").isEmpty()) {
                JsonNode route = response.get("routes").get(0);
                double meters = route.path("distanceMeters").asDouble(0);
                String durationStr = route.path("duration").asText("");
                double roadKm = BigDecimal.valueOf(meters / 1000.0).setScale(2, RoundingMode.HALF_UP).doubleValue();
                Integer minutes = parseDurationMinutes(durationStr);
                return new RouteDistanceResult(straightKm, roadKm, minutes, "GOOGLE_ROUTES_API", null);
            }
        } catch (Exception ex) {
            log.warn("Google Routes API call failed, falling back to Haversine: {}", ex.getMessage());
        }
        return new RouteDistanceResult(straightKm, null, null, "HAVERSINE_FALLBACK",
                "Could not fetch live road route from Google Routes API. Showing straight-line distance.");
    }

    private Integer parseDurationMinutes(String durationStr) {
        if (durationStr == null || !durationStr.endsWith("s")) {
            return null;
        }
        try {
            long seconds = Long.parseLong(durationStr.substring(0, durationStr.length() - 1));
            return (int) Math.max(1, Math.round(seconds / 60.0));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public record RouteDistanceResult(
            Double straightLineKm,
            Double roadDistanceKm,
            Integer estimatedMinutes,
            String source,
            String note
    ) {
    }
}
