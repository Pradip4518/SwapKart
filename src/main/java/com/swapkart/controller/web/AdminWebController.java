package com.swapkart.controller.web;

import com.swapkart.dto.category.CategoryDto;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.ExchangeStatus;
import com.swapkart.enums.ProductStatus;
import com.swapkart.enums.ReportStatus;
import com.swapkart.exception.ApiException;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminWebController {

    private final AdminService adminService;
    private final CategoryService categoryService;
    private final ProductService productService;
    private final ExchangeService exchangeService;
    private final ReportService reportService;

    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("stats", adminService.getAdminDashboard());
        model.addAttribute("recentExchanges", adminService.listExchanges(null, null, 0, 5).getContent());
        model.addAttribute("openReports", reportService.getReports(ReportStatus.OPEN, 0, 5).getContent());
        model.addAttribute("activeNav", "dashboard");
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String users(@RequestParam(required = false) String q,
                        @RequestParam(required = false) AccountStatus status,
                        @RequestParam(defaultValue = "0") int page,
                        Model model) {
        model.addAttribute("users", adminService.listUsers(q, status, page, 20));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("statuses", AccountStatus.values());
        model.addAttribute("activeNav", "users");
        return "admin/users";
    }

    @PostMapping("/users/{id}/status")
    public String updateUserStatus(@PathVariable Long id, @RequestParam AccountStatus status, RedirectAttributes ra) {
        try {
            adminService.updateUserStatus(id, SecurityUtils.requireCurrentUserId(), status);
            ra.addFlashAttribute("successMessage", "User status updated to " + status);
        } catch (ApiException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/products")
    public String products(@RequestParam(required = false) String q,
                           @RequestParam(required = false) ProductStatus status,
                           @RequestParam(required = false) Long categoryId,
                           @RequestParam(defaultValue = "0") int page,
                           Model model) {
        model.addAttribute("products", adminService.listProducts(q, status, categoryId, page, 20));
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("statuses", ProductStatus.values());
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("activeNav", "products");
        return "admin/products";
    }

    @PostMapping("/products/{id}/delete")
    public String deleteProduct(@PathVariable Long id, RedirectAttributes ra) {
        try {
            productService.deleteProduct(id, SecurityUtils.requireCurrentUserId(), true);
            ra.addFlashAttribute("successMessage", "Product removed.");
        } catch (ApiException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/featured")
    public String toggleFeatured(@PathVariable Long id, RedirectAttributes ra) {
        adminService.toggleProductFeatured(id);
        ra.addFlashAttribute("successMessage", "Featured flag updated.");
        return "redirect:/admin/products";
    }

    @GetMapping("/categories")
    public String categories(Model model) {
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("newCategory", new CategoryDto.SaveRequest());
        model.addAttribute("activeNav", "categories");
        return "admin/categories";
    }

    @PostMapping("/categories")
    public String createCategory(@ModelAttribute CategoryDto.SaveRequest req, RedirectAttributes ra) {
        try {
            categoryService.createCategory(req);
            ra.addFlashAttribute("successMessage", "Category created.");
        } catch (ApiException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/{id}/delete")
    public String deleteCategory(@PathVariable Long id, RedirectAttributes ra) {
        try {
            categoryService.deleteCategory(id);
            ra.addFlashAttribute("successMessage", "Category deleted.");
        } catch (ApiException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @GetMapping("/exchanges")
    public String exchanges(@RequestParam(required = false) String q,
                            @RequestParam(required = false) ExchangeStatus status,
                            @RequestParam(defaultValue = "0") int page,
                            Model model) {
        model.addAttribute("exchanges", adminService.listExchanges(q, status, page, 20));
        model.addAttribute("statuses", ExchangeStatus.values());
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("activeNav", "exchanges");
        return "admin/exchanges";
    }

    @PostMapping("/exchanges/{id}/cancel")
    public String cancelExchange(@PathVariable Long id, RedirectAttributes ra) {
        try {
            exchangeService.cancelExchange(id, SecurityUtils.requireCurrentUserId(), true, "Cancelled by admin");
            ra.addFlashAttribute("successMessage", "Exchange cancelled.");
        } catch (ApiException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/exchanges";
    }

    @GetMapping("/reports")
    public String reports(@RequestParam(required = false) ReportStatus status,
                          @RequestParam(defaultValue = "0") int page,
                          Model model) {
        model.addAttribute("reports", reportService.getReports(status, page, 20));
        model.addAttribute("statuses", ReportStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("activeNav", "reports");
        return "admin/reports";
    }

    @GetMapping("/reviews")
    public String reviews(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("reviews", adminService.listReviews(page, 20));
        model.addAttribute("activeNav", "reviews");
        return "admin/reviews";
    }

    @PostMapping("/reviews/{id}/delete")
    public String deleteReview(@PathVariable Long id, RedirectAttributes ra) {
        adminService.deleteReview(id);
        ra.addFlashAttribute("successMessage", "Review deleted.");
        return "redirect:/admin/reviews";
    }

    @GetMapping("/analytics")
    public String analytics(Model model) {
        model.addAttribute("stats", adminService.getAdminDashboard());
        model.addAttribute("activeNav", "analytics");
        return "admin/analytics";
    }
}
