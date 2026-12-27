package com.swapkart.controller.web;

import com.swapkart.dto.product.ProductSaveRequest;
import com.swapkart.dto.user.UpdateProfileRequest;
import com.swapkart.enums.ExchangeStatus;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import com.swapkart.exception.ApiException;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class UserWebController {

    private final AdminService adminService;
    private final UserService userService;
    private final ProductService productService;
    private final CategoryService categoryService;
    private final ExchangeService exchangeService;
    private final MatchingService matchingService;
    private final NotificationService notificationService;
    private final MessageService messageService;
    private final ReviewService reviewService;
    private final ImageStorageService imageStorageService;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("profile", userService.getProfile(userId));
        model.addAttribute("stats", adminService.getUserDashboard(userId));
        model.addAttribute("recentExchanges", exchangeService.getMyExchanges(userId, null, 0, 5).getContent());
        model.addAttribute("recentNotifications", notificationService.getRecentForUser(userId));
        model.addAttribute("smartMatches", matchingService.findMatchesForUser(userId, 6));
        return "user/dashboard";
    }

    @GetMapping("/my-products")
    public String myProducts(@RequestParam(required = false) ProductStatus status, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("products", productService.getUserProducts(userId, status));
        model.addAttribute("selectedStatus", status);
        model.addAttribute("statuses", ProductStatus.values());
        return "user/my-products";
    }

    @GetMapping("/products/new")
    public String newProductForm(Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var profile = userService.getProfile(userId);
        ProductSaveRequest req = new ProductSaveRequest();
        req.setCity(profile.getCity());
        req.setState(profile.getState());
        req.setLocationName(profile.getLocationName());
        req.setLatitude(profile.getLatitude());
        req.setLongitude(profile.getLongitude());
        model.addAttribute("productRequest", req);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("conditions", ProductCondition.values());
        model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
        model.addAttribute("editMode", false);
        return "products/form";
    }

    @PostMapping("/products/new")
    public String createProduct(@Valid @ModelAttribute("productRequest") ProductSaveRequest req,
                                BindingResult result,
                                @RequestParam(value = "images", required = false) List<MultipartFile> images,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.getActiveCategories());
            model.addAttribute("conditions", ProductCondition.values());
            model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
            model.addAttribute("editMode", false);
            return "products/form";
        }
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            var created = productService.createProduct(userId, req, images);
            redirectAttributes.addFlashAttribute("successMessage", "Product '" + created.getName() + "' published!");
            return "redirect:/products/" + created.getId();
        } catch (ApiException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("categories", categoryService.getActiveCategories());
            model.addAttribute("conditions", ProductCondition.values());
            model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
            model.addAttribute("editMode", false);
            return "products/form";
        }
    }

    @GetMapping("/products/{id:[0-9]+}/edit")
    public String editProductForm(@PathVariable Long id, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var product = productService.getProductDetail(id, null, null, false);
        if (!SecurityUtils.isAdmin() && !product.getOwner().getId().equals(userId)) {
            return "redirect:/error?code=403";
        }
        ProductSaveRequest req = new ProductSaveRequest();
        req.setName(product.getName());
        req.setCategoryId(product.getCategoryId());
        req.setPreferredCategoryId(product.getPreferredCategoryId());
        req.setDescription(product.getDescription());
        req.setEstimatedValue(product.getEstimatedValue());
        req.setCondition(product.getCondition());
        req.setPreferredExchangeItems(product.getPreferredExchangeItems());
        req.setLocationName(product.getLocationName());
        req.setCity(product.getCity());
        req.setState(product.getState());
        req.setLatitude(product.getApproximateLatitude());
        req.setLongitude(product.getApproximateLongitude());
        req.setStatus(product.getStatus());

        model.addAttribute("productRequest", req);
        model.addAttribute("product", product);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("conditions", ProductCondition.values());
        model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
        model.addAttribute("editMode", true);
        return "products/form";
    }

    @PostMapping("/products/{id:[0-9]+}/edit")
    public String updateProduct(@PathVariable Long id,
                                @Valid @ModelAttribute("productRequest") ProductSaveRequest req,
                                BindingResult result,
                                @RequestParam(value = "images", required = false) List<MultipartFile> images,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        if (result.hasErrors()) {
            model.addAttribute("product", productService.getProductDetail(id, null, null, false));
            model.addAttribute("categories", categoryService.getActiveCategories());
            model.addAttribute("conditions", ProductCondition.values());
            model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
            model.addAttribute("editMode", true);
            return "products/form";
        }
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            productService.updateProduct(id, userId, SecurityUtils.isAdmin(), req, images);
            redirectAttributes.addFlashAttribute("successMessage", "Product updated successfully!");
            return "redirect:/products/" + id;
        } catch (ApiException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("product", productService.getProductDetail(id, null, null, false));
            model.addAttribute("categories", categoryService.getActiveCategories());
            model.addAttribute("conditions", ProductCondition.values());
            model.addAttribute("cloudinaryEnabled", imageStorageService.isCloudinaryEnabled());
            model.addAttribute("editMode", true);
            return "products/form";
        }
    }

    @PostMapping("/products/{id:[0-9]+}/delete")
    public String deleteProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.deleteProduct(id, SecurityUtils.requireCurrentUserId(), SecurityUtils.isAdmin());
            redirectAttributes.addFlashAttribute("successMessage", "Product removed.");
        } catch (ApiException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/my-products";
    }

    @GetMapping("/exchanges")
    public String myExchanges(@RequestParam(required = false) ExchangeStatus status,
                              @RequestParam(defaultValue = "0") int page,
                              Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("exchanges", exchangeService.getMyExchanges(userId, status, page, 12));
        model.addAttribute("statuses", ExchangeStatus.values());
        model.addAttribute("selectedStatus", status);
        return "exchanges/list";
    }

    @GetMapping("/my-offers")
    public String myOffers(Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("sentExchanges", exchangeService.getSentExchanges(userId));
        model.addAttribute("receivedExchanges", exchangeService.getReceivedExchanges(userId));
        return "exchanges/my-offers";
    }

    @GetMapping("/exchanges/new")
    public String newExchangeBuilder(@RequestParam Long targetProductId, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var targetProduct = productService.getProductDetail(targetProductId, null, null, false);
        if (targetProduct.getOwner().getId().equals(userId)) {
            return "redirect:/products/" + targetProductId;
        }
        Long ownerId = targetProduct.getOwner().getId();
        model.addAttribute("targetProduct", targetProduct);
        model.addAttribute("myProducts", productService.getUserProducts(userId, ProductStatus.AVAILABLE));
        model.addAttribute("ownerProducts", productService.getUserProducts(ownerId, ProductStatus.AVAILABLE));
        return "exchanges/builder";
    }

    @GetMapping("/exchanges/{id:[0-9]+}")
    public String exchangeDetail(@PathVariable Long id, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var exchange = exchangeService.getExchangeById(id, userId, SecurityUtils.isAdmin());
        model.addAttribute("exchange", exchange);
        model.addAttribute("requesterProducts", productService.getUserProducts(exchange.getRequester().getId(), ProductStatus.AVAILABLE));
        model.addAttribute("receiverProducts", productService.getUserProducts(exchange.getReceiver().getId(), ProductStatus.AVAILABLE));
        String conversationKey = com.swapkart.entity.Message.buildConversationKey(
                exchange.getRequester().getId(), exchange.getReceiver().getId(), exchange.getId());
        model.addAttribute("conversationKey", conversationKey);
        model.addAttribute("exchangeMessages", messageService.getConversationMessages(conversationKey, userId));
        return "exchanges/detail";
    }

    @GetMapping("/messages")
    public String messages(@RequestParam(required = false) String conversation, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var conversations = messageService.getConversations(userId);
        model.addAttribute("conversations", conversations);
        String activeKey = conversation;
        if (activeKey == null && !conversations.isEmpty()) {
            activeKey = conversations.get(0).getConversationKey();
        }
        model.addAttribute("activeConversationKey", activeKey);
        if (activeKey != null) {
            try {
                model.addAttribute("activeMessages", messageService.getConversationMessages(activeKey, userId));
                final String key = activeKey;
                model.addAttribute("activeSummary", conversations.stream()
                        .filter(c -> c.getConversationKey().equals(key)).findFirst().orElse(null));
            } catch (ApiException ex) {
                model.addAttribute("activeMessages", List.of());
            }
        } else {
            model.addAttribute("activeMessages", List.of());
        }
        return "user/messages";
    }

    @GetMapping("/notifications")
    public String notifications(@RequestParam(defaultValue = "0") int page, Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("notifications", notificationService.getForUser(userId, page, 20));
        return "user/notifications";
    }

    @GetMapping("/reviews")
    public String reviews(Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        model.addAttribute("profile", userService.getProfile(userId));
        model.addAttribute("receivedReviews", reviewService.getReviewsForUser(userId));
        model.addAttribute("givenReviews", reviewService.getReviewsByUser(userId));
        return "user/reviews";
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        var profile = userService.getProfile(userId);
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName(profile.getFullName());
        req.setPhoneNumber(profile.getPhoneNumber());
        req.setBio(profile.getBio());
        req.setLocationName(profile.getLocationName());
        req.setCity(profile.getCity());
        req.setState(profile.getState());
        req.setLatitude(profile.getLatitude());
        req.setLongitude(profile.getLongitude());
        model.addAttribute("profile", profile);
        model.addAttribute("updateRequest", req);
        return "user/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("updateRequest") UpdateProfileRequest req,
                                BindingResult result,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        Long userId = SecurityUtils.requireCurrentUserId();
        if (result.hasErrors()) {
            model.addAttribute("profile", userService.getProfile(userId));
            return "user/profile";
        }
        userService.updateProfile(userId, req);
        redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully!");
        return "redirect:/profile";
    }

    @PostMapping("/profile/image")
    public String uploadAvatar(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            userService.updateProfileImage(SecurityUtils.requireCurrentUserId(), file);
            redirectAttributes.addFlashAttribute("successMessage", "Profile photo updated!");
        } catch (ApiException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/profile";
    }
}
