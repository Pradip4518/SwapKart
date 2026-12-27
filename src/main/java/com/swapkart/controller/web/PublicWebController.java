package com.swapkart.controller.web;

import com.swapkart.dto.ContactRequest;
import com.swapkart.dto.PageResponse;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.entity.ContactInquiry;
import com.swapkart.enums.ProductCondition;
import com.swapkart.repository.ContactInquiryRepository;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class PublicWebController {

    private final CategoryService categoryService;
    private final ProductService productService;
    private final UserService userService;
    private final ReviewService reviewService;
    private final MatchingService matchingService;
    private final MapsService mapsService;
    private final ContactInquiryRepository contactInquiryRepository;

    @GetMapping("/")
    public String home(Model model) {
        Long userId = SecurityUtils.getCurrentUserIdOrNull();
        Double lat = null, lon = null;
        if (userId != null) {
            var profile = userService.getProfile(userId);
            lat = profile.getLatitude();
            lon = profile.getLongitude();
            model.addAttribute("smartMatches", matchingService.findMatchesForUser(userId, 4));
        }
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("featuredProducts", productService.getFeaturedProducts(4, lat, lon));
        model.addAttribute("recentProducts", productService.getRecentProducts(8, lat, lon));
        if (lat != null && lon != null) {
            model.addAttribute("nearbyProducts", productService.findNearbyProducts(lat, lon, 30, null, userId).stream().limit(4).toList());
        } else {
            model.addAttribute("nearbyProducts", productService.getRecentProducts(4, null, null));
        }
        return "home";
    }

    @GetMapping("/products")
    public String browseProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) ProductCondition condition,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(required = false) Double maxDistanceKm,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            Model model) {

        Long userId = SecurityUtils.getCurrentUserIdOrNull();
        if ((lat == null || lon == null) && userId != null) {
            var profile = userService.getProfile(userId);
            lat = profile.getLatitude();
            lon = profile.getLongitude();
        }
        PageResponse<ProductDto> results = productService.searchProducts(
                q, categoryId, condition, minPrice, maxPrice, location,
                lat, lon, maxDistanceKm, sort, page, 12, null);

        model.addAttribute("results", results);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("conditions", ProductCondition.values());
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("condition", condition);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("location", location);
        model.addAttribute("lat", lat);
        model.addAttribute("lon", lon);
        model.addAttribute("maxDistanceKm", maxDistanceKm);
        model.addAttribute("sort", sort);
        return "products/browse";
    }

    @GetMapping("/products/{id:[0-9]+}")
    public String productDetail(@PathVariable Long id, Model model) {
        Long userId = SecurityUtils.getCurrentUserIdOrNull();
        Double lat = null, lon = null;
        if (userId != null) {
            var profile = userService.getProfile(userId);
            lat = profile.getLatitude();
            lon = profile.getLongitude();
            model.addAttribute("myAvailableProducts", productService.getUserProducts(userId, com.swapkart.enums.ProductStatus.AVAILABLE));
        }
        ProductDto product = productService.getProductDetail(id, lat, lon, true);
        model.addAttribute("product", product);
        model.addAttribute("isOwner", userId != null && product.getOwner() != null && userId.equals(product.getOwner().getId()));
        model.addAttribute("ownerReviews", reviewService.getReviewsForUser(product.getOwner().getId()));
        model.addAttribute("similarProducts", productService.searchProducts(
                null, product.getCategoryId(), null, null, null, null, lat, lon, null, "newest", 0, 4, null).getContent()
                .stream().filter(p -> !p.getId().equals(id)).limit(4).toList());
        return "products/detail";
    }

    @GetMapping("/nearby")
    public String nearbyMap(
            @RequestParam(defaultValue = "25") double radiusKm,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            Model model) {
        Long userId = SecurityUtils.getCurrentUserIdOrNull();
        double defaultLat = 12.9716;
        double defaultLon = 77.5946;
        if (userId != null && (lat == null || lon == null)) {
            var profile = userService.getProfile(userId);
            if (profile.getLatitude() != null && profile.getLongitude() != null) {
                lat = profile.getLatitude();
                lon = profile.getLongitude();
            }
        }
        double centerLat = lat != null ? lat : defaultLat;
        double centerLon = lon != null ? lon : defaultLon;
        List<ProductDto> nearby = productService.findNearbyProducts(centerLat, centerLon, radiusKm, categoryId, userId);

        model.addAttribute("centerLat", centerLat);
        model.addAttribute("centerLon", centerLon);
        model.addAttribute("radiusKm", radiusKm);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("nearbyProducts", nearby);
        model.addAttribute("googleMapsApiKey", mapsService.getGoogleMapsApiKey());
        return "products/nearby";
    }

    @GetMapping("/users/{id:[0-9]+}")
    public String publicUserProfile(@PathVariable Long id, Model model) {
        model.addAttribute("profileUser", userService.getPublicProfile(id));
        model.addAttribute("listings", productService.getUserProducts(id, com.swapkart.enums.ProductStatus.AVAILABLE));
        model.addAttribute("reviews", reviewService.getReviewsForUser(id));
        return "user/public-profile";
    }

    @GetMapping("/about")
    public String about() {
        return "pages/about";
    }

    @GetMapping("/contact")
    public String contactForm(Model model) {
        model.addAttribute("contactRequest", new ContactRequest());
        return "pages/contact";
    }

    @PostMapping("/contact")
    public String submitContact(@Valid @ModelAttribute ContactRequest contactRequest,
                                BindingResult result,
                                RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return "pages/contact";
        }
        contactInquiryRepository.save(ContactInquiry.builder()
                .name(contactRequest.getName().trim())
                .email(contactRequest.getEmail().trim())
                .subject(contactRequest.getSubject().trim())
                .message(contactRequest.getMessage().trim())
                .build());
        redirectAttributes.addFlashAttribute("successMessage", "Thank you for contacting SwapKart! We will respond shortly.");
        return "redirect:/contact";
    }

    @GetMapping("/privacy")
    public String privacy() {
        return "pages/privacy";
    }

    @GetMapping("/terms")
    public String terms() {
        return "pages/terms";
    }
}
