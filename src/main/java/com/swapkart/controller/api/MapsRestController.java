package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.service.MapsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/maps")
@RequiredArgsConstructor
@Tag(name = "Maps & Routes")
public class MapsRestController {

    private final MapsService mapsService;

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConfig() {
        boolean mapsConfigured = mapsService.isGoogleMapsConfigured();
        boolean routesConfigured = mapsService.isGoogleRoutesConfigured();
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "configured", mapsConfigured,
                "routesConfigured", routesConfigured,
                "provider", "google-maps",
                "message", mapsConfigured
                        ? "Google Maps Platform is configured."
                        : "Set GOOGLE_MAPS_API_KEY (and optional GOOGLE_ROUTES_API_KEY) in environment variables to enable Google Maps and road-route calculations."
        )));
    }

    @GetMapping("/route")
    public ResponseEntity<ApiResponse<MapsService.RouteDistanceResult>> calculateRoute(
            @RequestParam double originLat,
            @RequestParam double originLon,
            @RequestParam double destLat,
            @RequestParam double destLon) {
        return ResponseEntity.ok(ApiResponse.ok(mapsService.calculateRoute(originLat, originLon, destLat, destLon)));
    }
}
