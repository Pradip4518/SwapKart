package com.swapkart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.swapkart.dto.auth.LoginRequest;
import com.swapkart.dto.auth.RegisterRequest;
import com.swapkart.dto.exchange.ExchangeRequests;
import com.swapkart.dto.product.ProductSaveRequest;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.entity.Category;
import com.swapkart.entity.User;
import com.swapkart.enums.*;
import com.swapkart.repository.CategoryRepository;
import com.swapkart.repository.ExchangeRequestRepository;
import com.swapkart.repository.ProductRepository;
import com.swapkart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SwapKartIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ExchangeRequestRepository exchangeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Category bikesCategory;
    private Category laptopsCategory;
    private Category audioCategory;

    @BeforeEach
    void setupCategories() {
        bikesCategory = categoryRepository.findBySlugIgnoreCase("bicycles").orElseGet(() ->
                categoryRepository.save(Category.builder().name("Bicycles").slug("bicycles").active(true).build()));
        laptopsCategory = categoryRepository.findBySlugIgnoreCase("computers-and-laptops").orElseGet(() ->
                categoryRepository.save(Category.builder().name("Computers and Laptops").slug("computers-and-laptops").active(true).build()));
        audioCategory = categoryRepository.findBySlugIgnoreCase("electronics").orElseGet(() ->
                categoryRepository.save(Category.builder().name("Electronics").slug("electronics").active(true).build()));
    }

    private String registerAndGetToken(String name, String email, double lat, double lon) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setFullName(name);
        req.setEmail(email);
        req.setPassword("SecurePass123");
        req.setCity("Bengaluru");
        req.setState("Karnataka");
        req.setLocationName("Test Area");
        req.setLatitude(lat);
        req.setLongitude(lon);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    private Long createProduct(String token, String name, Long catId, Long prefCatId,
                               String prefText, BigDecimal value, double lat, double lon) throws Exception {
        ProductSaveRequest req = new ProductSaveRequest();
        req.setName(name);
        req.setCategoryId(catId);
        req.setPreferredCategoryId(prefCatId);
        req.setPreferredExchangeItems(prefText);
        req.setDescription("High quality well-maintained item ready for swap testing.");
        req.setEstimatedValue(value);
        req.setCondition(ProductCondition.LIKE_NEW);
        req.setCity("Bengaluru");
        req.setLatitude(lat);
        req.setLongitude(lon);

        MvcResult result = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("id").asLong();
    }

    @Test
    @DisplayName("Auth: register, duplicate email rejection, login, and wrong password failure")
    void testAuthWorkflows() throws Exception {
        String email = "auth-" + System.nanoTime() + "@swapkart.test";
        registerAndGetToken("Alice Auth", email, 12.97, 77.60);

        // Duplicate email must fail with 409 Conflict
        RegisterRequest dup = new RegisterRequest();
        dup.setFullName("Alice Two");
        dup.setEmail(email);
        dup.setPassword("SecurePass123");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dup)))
                .andExpect(status().isConflict());

        // Valid login succeeds
        LoginRequest login = new LoginRequest();
        login.setEmail(email);
        login.setPassword("SecurePass123");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

        // Wrong password fails
        login.setPassword("WrongPass999");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Products: ownership validation, search, and nearby discovery")
    void testProductOwnershipAndDiscovery() throws Exception {
        long ts = System.nanoTime();
        String aliceToken = registerAndGetToken("Alice Owner", "alice-p-" + ts + "@test.com", 12.9716, 77.5946);
        String bobToken = registerAndGetToken("Bob Other", "bob-p-" + ts + "@test.com", 12.9750, 77.6000);

        Long prodId = createProduct(aliceToken, "UniqueTrekBike" + ts, bikesCategory.getId(), laptopsCategory.getId(),
                "Laptop", new BigDecimal("25000.00"), 12.9716, 77.5946);

        // Bob cannot edit Alice's product
        ProductSaveRequest hack = new ProductSaveRequest();
        hack.setName("Hacked Name");
        hack.setCategoryId(bikesCategory.getId());
        hack.setDescription("Attempted unauthorized edit of another user's product.");
        hack.setEstimatedValue(new BigDecimal("100.00"));
        hack.setCondition(ProductCondition.FAIR);
        mockMvc.perform(put("/api/products/" + prodId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hack)))
                .andExpect(status().isForbidden());

        // Bob cannot delete Alice's product
        mockMvc.perform(delete("/api/products/" + prodId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Search finds Alice's product
        mockMvc.perform(get("/api/products/search").param("q", "UniqueTrekBike" + ts))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(prodId));

        // Nearby finds Alice's product from Bob's coordinates
        mockMvc.perform(get("/api/products/nearby")
                        .param("lat", "12.9750")
                        .param("lon", "77.6000")
                        .param("radiusKm", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + prodId + ")]").exists());
    }

    @Test
    @DisplayName("Full Exchange Lifecycle: multi-product + cash counteroffer + reservation + conflict block + dual confirm + review")
    void testMultiProductExchangeLifecycle() throws Exception {
        long ts = System.nanoTime();
        String userAToken = registerAndGetToken("Aarav Trader", "aarav-ex-" + ts + "@test.com", 12.9784, 77.6408);
        String userBToken = registerAndGetToken("Priya Trader", "priya-ex-" + ts + "@test.com", 12.9352, 77.6245);
        String userCToken = registerAndGetToken("Charlie Rival", "charlie-ex-" + ts + "@test.com", 12.9200, 77.6200);

        Long bikeId = createProduct(userAToken, "Mountain Bicycle", bikesCategory.getId(), laptopsCategory.getId(), "Laptop", new BigDecimal("20000.00"), 12.9784, 77.6408);
        Long headphonesId = createProduct(userAToken, "ANC Headphones", audioCategory.getId(), laptopsCategory.getId(), "Laptop", new BigDecimal("8000.00"), 12.9784, 77.6408);
        Long laptopId = createProduct(userBToken, "Dell Laptop", laptopsCategory.getId(), bikesCategory.getId(), "Bicycle", new BigDecimal("30000.00"), 12.9352, 77.6245);
        Long charlieItem = createProduct(userCToken, "Camera Gear", audioCategory.getId(), laptopsCategory.getId(), "Laptop", new BigDecimal("29000.00"), 12.9200, 77.6200);

        // Smart matching recommends Dell Laptop to Aarav!
        mockMvc.perform(get("/api/products/matches").header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.product.id == " + laptopId + ")]").exists());

        // Self-exchange must be blocked
        ExchangeRequests.CreateExchangeRequest selfEx = new ExchangeRequests.CreateExchangeRequest();
        selfEx.setOfferedProductIds(List.of(bikeId));
        selfEx.setRequestedProductIds(List.of(headphonesId));
        mockMvc.perform(post("/api/exchanges")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfEx)))
                .andExpect(status().isBadRequest());

        // Aarav proposes 2-for-1 (Bike + Headphones) + PAY 1000 for Priya's Laptop
        ExchangeRequests.CreateExchangeRequest createReq = new ExchangeRequests.CreateExchangeRequest();
        createReq.setOfferedProductIds(List.of(bikeId, headphonesId));
        createReq.setRequestedProductIds(List.of(laptopId));
        createReq.setCashDirection(CashDirection.PAY);
        createReq.setCashAmount(new BigDecimal("1000.00"));
        createReq.setMessage("Happy to add 1000 cash for your laptop.");

        MvcResult createdRes = mockMvc.perform(post("/api/exchanges")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalOfferedValue").value(28000))
                .andExpect(jsonPath("$.data.totalRequestedValue").value(30000))
                .andExpect(jsonPath("$.data.exchangeTypeLabel").value("2 items ↔ 1 item"))
                .andReturn();
        Long exchangeId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Charlie also submits a competing request for Priya's laptop (allowed while still REQUESTED)
        ExchangeRequests.CreateExchangeRequest rivalReq = new ExchangeRequests.CreateExchangeRequest();
        rivalReq.setOfferedProductIds(List.of(charlieItem));
        rivalReq.setRequestedProductIds(List.of(laptopId));
        MvcResult rivalRes = mockMvc.perform(post("/api/exchanges")
                        .header("Authorization", "Bearer " + userCToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rivalReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long rivalExchangeId = objectMapper.readTree(rivalRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Aarav cannot accept his own proposal
        mockMvc.perform(put("/api/exchanges/" + exchangeId + "/accept")
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isForbidden());

        // Priya sends a counteroffer asking for 2000 cash instead
        ExchangeRequests.CounterOfferRequest counter = new ExchangeRequests.CounterOfferRequest();
        counter.setCashDirection(CashDirection.PAY);
        counter.setCashAmount(new BigDecimal("2000.00"));
        counter.setMessage("Can we do 2000 cash difference?");
        mockMvc.perform(post("/api/exchanges/" + exchangeId + "/offers")
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(counter)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("NEGOTIATING"))
                .andExpect(jsonPath("$.data.offers.length()").value(2));

        // Aarav accepts Priya's counteroffer -> products become RESERVED & rival request is auto-cancelled!
        mockMvc.perform(put("/api/exchanges/" + exchangeId + "/accept")
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AGREED"));

        assertThat(productRepository.findById(bikeId).orElseThrow().getStatus()).isEqualTo(ProductStatus.RESERVED);
        assertThat(productRepository.findById(headphonesId).orElseThrow().getStatus()).isEqualTo(ProductStatus.RESERVED);
        assertThat(productRepository.findById(laptopId).orElseThrow().getStatus()).isEqualTo(ProductStatus.RESERVED);
        assertThat(exchangeRepository.findById(rivalExchangeId).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.CANCELLED);

        // New request involving a reserved product must fail with 409 Conflict
        ExchangeRequests.CreateExchangeRequest conflictReq = new ExchangeRequests.CreateExchangeRequest();
        conflictReq.setOfferedProductIds(List.of(charlieItem));
        conflictReq.setRequestedProductIds(List.of(laptopId));
        mockMvc.perform(post("/api/exchanges")
                        .header("Authorization", "Bearer " + userCToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictReq)))
                .andExpect(status().isConflict());

        // Arrange meeting
        ExchangeRequests.ArrangeMeetingRequest meet = new ExchangeRequests.ArrangeMeetingRequest();
        meet.setMeetingLocationName("Indiranagar Metro Station");
        meet.setMeetingTime(Instant.now().plus(1, ChronoUnit.DAYS));
        mockMvc.perform(put("/api/exchanges/" + exchangeId + "/meeting")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(meet)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("MEETING_ARRANGED"));

        // Review before COMPLETED must fail
        ReviewDtos.CreateReviewRequest earlyRev = new ReviewDtos.CreateReviewRequest();
        earlyRev.setExchangeId(exchangeId);
        earlyRev.setRating(5);
        earlyRev.setComment("Great!");
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(earlyRev)))
                .andExpect(status().isBadRequest());

        // First confirmation keeps status MEETING_ARRANGED
        mockMvc.perform(put("/api/exchanges/" + exchangeId + "/complete")
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("MEETING_ARRANGED"))
                .andExpect(jsonPath("$.data.requesterConfirmed").value(true));

        // Second confirmation marks exchange COMPLETED & products EXCHANGED
        mockMvc.perform(put("/api/exchanges/" + exchangeId + "/complete")
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        assertThat(productRepository.findById(laptopId).orElseThrow().getStatus()).isEqualTo(ProductStatus.EXCHANGED);

        // Submit review after completion succeeds
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(earlyRev)))
                .andExpect(status().isCreated());

        // Duplicate review rejected with 409 Conflict
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(earlyRev)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Admin Authorization: regular users forbidden, admin permitted")
    void testAdminAuthorization() throws Exception {
        long ts = System.nanoTime();
        String userToken = registerAndGetToken("Regular User", "reg-" + ts + "@test.com", 12.97, 77.59);

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String adminEmail = "admin-" + ts + "@test.com";
        userRepository.save(User.builder()
                .fullName("Admin User")
                .email(adminEmail)
                .passwordHash(passwordEncoder.encode("AdminPass123"))
                .role(Role.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());

        LoginRequest login = new LoginRequest();
        login.setEmail(adminEmail);
        login.setPassword("AdminPass123");
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Web Error Handling: missing product returns 404 error page cleanly")
    void testWebNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("pages/error"));
    }
}
