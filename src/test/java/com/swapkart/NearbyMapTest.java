package com.swapkart;

import com.swapkart.config.AppProperties;
import com.swapkart.entity.Category;
import com.swapkart.entity.Product;
import com.swapkart.entity.User;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import com.swapkart.enums.Role;
import com.swapkart.repository.CategoryRepository;
import com.swapkart.repository.ProductRepository;
import com.swapkart.repository.UserRepository;
import com.swapkart.security.JwtService;
import com.swapkart.service.MapsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NearbyMapTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MapsService mapsService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AppProperties appProperties;

    @Test
    @DisplayName("/api/maps/config reports Google Maps status and never leaks API keys")
    void testMapConfigReportsStatusWithoutLeakingKeys() throws Exception {
        String origMaps = appProperties.getGoogle().getMapsApiKey();
        String origRoutes = appProperties.getGoogle().getRoutesApiKey();
        try {
            appProperties.getGoogle().setMapsApiKey("");
            appProperties.getGoogle().setRoutesApiKey("");

            mockMvc.perform(get("/api/maps/config"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.provider").value("google-maps"))
                    .andExpect(jsonPath("$.data.configured").value(false))
                    .andExpect(jsonPath("$.data.routesConfigured").value(false));

            appProperties.getGoogle().setMapsApiKey("test-browser-key-never-return");
            appProperties.getGoogle().setRoutesApiKey("test-server-routes-key-never-return");

            MvcResult res = mockMvc.perform(get("/api/maps/config"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.configured").value(true))
                    .andExpect(jsonPath("$.data.routesConfigured").value(true))
                    .andReturn();
            assertThat(res.getResponse().getContentAsString())
                    .doesNotContain("test-browser-key-never-return")
                    .doesNotContain("test-server-routes-key-never-return");
        } finally {
            appProperties.getGoogle().setMapsApiKey(origMaps);
            appProperties.getGoogle().setRoutesApiKey(origRoutes);
        }
    }

    @Test
    @DisplayName("/api/maps/route falls back to Haversine straight-line distance when no key is configured")
    void testRouteFallsBackToHaversineWhenUnconfigured() throws Exception {
        String origMaps = appProperties.getGoogle().getMapsApiKey();
        String origRoutes = appProperties.getGoogle().getRoutesApiKey();
        try {
            appProperties.getGoogle().setMapsApiKey("");
            appProperties.getGoogle().setRoutesApiKey("");

            MapsService.RouteDistanceResult route = mapsService.calculateRoute(12.9784, 77.6408, 12.9352, 77.6245);
            assertThat(route.source()).isEqualTo("HAVERSINE");
            assertThat(route.straightLineKm()).isBetween(4.0, 6.5);
            assertThat(route.roadDistanceKm()).isNull();

            User user = userRepository.save(User.builder()
                    .fullName("Route Tester")
                    .email("route-" + System.nanoTime() + "@swapkart.test")
                    .passwordHash(passwordEncoder.encode("RoutePass123"))
                    .role(Role.USER)
                    .accountStatus(AccountStatus.ACTIVE)
                    .build());
            String token = jwtService.generateToken(user);

            mockMvc.perform(get("/api/maps/route")
                            .header("Authorization", "Bearer " + token)
                            .param("originLat", "12.9784")
                            .param("originLon", "77.6408")
                            .param("destLat", "12.9352")
                            .param("destLon", "77.6245"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.source").value("HAVERSINE"))
                    .andExpect(jsonPath("$.data.straightLineKm").isNumber())
                    .andExpect(jsonPath("$.data.roadDistanceKm").doesNotExist());
        } finally {
            appProperties.getGoogle().setMapsApiKey(origMaps);
            appProperties.getGoogle().setRoutesApiKey(origRoutes);
        }
    }

    @Test
    @DisplayName("MapsService calls Google Routes API with server-side key and falls back to Haversine on error")
    void testGoogleRoutesApiAndFallbackOnError() {
        AppProperties props = new AppProperties();
        props.getGoogle().setMapsApiKey("browser-only-key");
        props.getGoogle().setRoutesApiKey("server-routes-secret");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer mockServer = MockRestServiceServer.bindTo(builder).build();
        MapsService service = new MapsService(props, builder.build());

        mockServer.expect(MockRestRequestMatchers.requestTo("https://routes.googleapis.com/directions/v2:computeRoutes"))
                .andExpect(MockRestRequestMatchers.method(HttpMethod.POST))
                .andExpect(MockRestRequestMatchers.header("X-Goog-Api-Key", "server-routes-secret"))
                .andRespond(MockRestResponseCreators.withSuccess("{\"routes\":[{\"distanceMeters\":6420,\"duration\":\"960s\"}]}", MediaType.APPLICATION_JSON));

        MapsService.RouteDistanceResult okResult = service.calculateRoute(12.9784, 77.6408, 12.9352, 77.6245);
        mockServer.verify();
        assertThat(okResult.source()).isEqualTo("GOOGLE_ROUTES_API");
        assertThat(okResult.roadDistanceKm()).isEqualTo(6.42);
        assertThat(okResult.estimatedMinutes()).isEqualTo(16);
        assertThat(okResult.straightLineKm()).isBetween(4.0, 6.5);

        mockServer.reset();
        mockServer.expect(MockRestRequestMatchers.requestTo("https://routes.googleapis.com/directions/v2:computeRoutes"))
                .andRespond(MockRestResponseCreators.withServerError());

        MapsService.RouteDistanceResult fallbackResult = service.calculateRoute(12.9784, 77.6408, 12.9352, 77.6245);
        mockServer.verify();
        assertThat(fallbackResult.source()).isEqualTo("HAVERSINE_FALLBACK");
        assertThat(fallbackResult.roadDistanceKm()).isNull();
        assertThat(fallbackResult.straightLineKm()).isBetween(4.0, 6.5);
    }

    @Test
    @DisplayName("/nearby removes Leaflet, renders Google Maps UI + presets + radius filtering, and hides server key")
    void testNearbyPageUsesGoogleMapsAndRemovesLeaflet() throws Exception {
        String origMaps = appProperties.getGoogle().getMapsApiKey();
        String origRoutes = appProperties.getGoogle().getRoutesApiKey();
        try {
            long ts = System.nanoTime();
            User owner = userRepository.save(User.builder()
                    .fullName("Map Tester")
                    .email("map-" + ts + "@swapkart.test")
                    .passwordHash(passwordEncoder.encode("MapPass123"))
                    .role(Role.USER)
                    .accountStatus(AccountStatus.ACTIVE)
                    .city("Bengaluru")
                    .build());
            Category cat = categoryRepository.findBySlugIgnoreCase("electronics").orElseGet(() ->
                    categoryRepository.save(Category.builder().name("Electronics").slug("electronics").active(true).build()));

            String nearName = "NearbyGoogleItem" + ts;
            String farName = "FarAwayItem" + ts;

            productRepository.save(Product.builder()
                    .owner(owner).category(cat).name(nearName)
                    .description("Located very close to Bengaluru center for Google Maps marker verification.")
                    .estimatedValue(new BigDecimal("12500.00"))
                    .condition(ProductCondition.LIKE_NEW)
                    .city("Bengaluru").latitude(12.9750).longitude(77.6000)
                    .status(ProductStatus.AVAILABLE).build());

            productRepository.save(Product.builder()
                    .owner(owner).category(cat).name(farName)
                    .description("Located in Mumbai, far outside the 25km Bengaluru radius.")
                    .estimatedValue(new BigDecimal("19000.00"))
                    .condition(ProductCondition.GOOD)
                    .city("Mumbai").latitude(19.0760).longitude(72.8777)
                    .status(ProductStatus.AVAILABLE).build());

            // 1. Without API key: shows clear config banner, listings still work, no Leaflet
            appProperties.getGoogle().setMapsApiKey("");
            appProperties.getGoogle().setRoutesApiKey("");
            String htmlNoKey = mockMvc.perform(get("/nearby")
                            .param("lat", "12.9716")
                            .param("lon", "77.5946")
                            .param("radiusKm", "25"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(htmlNoKey)
                    .contains("Google Maps API Key Not Configured")
                    .contains("data-radius=\"1\"")
                    .contains("data-radius=\"5\"")
                    .contains("data-radius=\"10\"")
                    .contains("data-radius=\"25\"")
                    .contains("data-radius=\"50\"")
                    .contains(nearName)
                    .doesNotContain(farName)
                    .doesNotContain("leaflet")
                    .doesNotContain("tile.openstreetmap.org")
                    .doesNotContain("maps.googleapis.com/maps/api/js");

            // 2. With API keys: loads Google Maps JS API, registers gm_authFailure, hides server Routes key
            appProperties.getGoogle().setMapsApiKey("browser-demo-key");
            appProperties.getGoogle().setRoutesApiKey("server-secret-routes-key");
            String htmlWithKey = mockMvc.perform(get("/nearby")
                            .param("lat", "12.9716")
                            .param("lon", "77.5946")
                            .param("radiusKm", "25"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(htmlWithKey)
                    .contains("https://maps.googleapis.com/maps/api/js?key=browser-demo-key&amp;callback=initSwapKartMap")
                    .contains("gm_authFailure")
                    .contains("initSwapKartMap")
                    .contains("View Product Details")
                    .doesNotContain("server-secret-routes-key")
                    .doesNotContain("leaflet")
                    .doesNotContain("tile.openstreetmap.org");
        } finally {
            appProperties.getGoogle().setMapsApiKey(origMaps);
            appProperties.getGoogle().setRoutesApiKey(origRoutes);
        }
    }
}
