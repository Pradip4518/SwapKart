package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.PageResponse;
import com.swapkart.dto.admin.AdminDtos;
import com.swapkart.dto.category.CategoryDto;
import com.swapkart.dto.exchange.ExchangeDto;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.dto.report.ReportDtos;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.dto.user.UserProfileDto;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.ExchangeStatus;
import com.swapkart.enums.ProductStatus;
import com.swapkart.enums.ReportStatus;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin")
public class AdminRestController {

    private final AdminService adminService;
    private final CategoryService categoryService;
    private final ProductService productService;
    private final ExchangeService exchangeService;
    private final ReportService reportService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<AdminDtos.AdminDashboardDto>> dashboard() {
        return ResponseEntity.ok(ApiResponse.ok(adminService.getAdminDashboard()));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<PageResponse<UserProfileDto>>> users(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.listUsers(q, status, page, size)));
    }

    @PutMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateUserStatus(
            @PathVariable Long id, @RequestParam AccountStatus status) {
        Long adminId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("User status updated.", adminService.updateUserStatus(id, adminId, status)));
    }

    @GetMapping("/products")
    public ResponseEntity<ApiResponse<PageResponse<ProductDto>>> products(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.listProducts(q, status, categoryId, page, size)));
    }

    @PutMapping("/products/{id}/featured")
    public ResponseEntity<ApiResponse<ProductDto>> toggleFeatured(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Featured state updated.", adminService.toggleProductFeatured(id)));
    }

    @PutMapping("/products/{id}/status")
    public ResponseEntity<ApiResponse<ProductDto>> updateProductStatus(
            @PathVariable Long id, @RequestParam ProductStatus status) {
        return ResponseEntity.ok(ApiResponse.ok("Product status updated.", adminService.updateProductStatus(id, status)));
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable Long id) {
        Long adminId = SecurityUtils.requireCurrentUserId();
        productService.deleteProduct(id, adminId, true);
        return ResponseEntity.ok(ApiResponse.okMessage("Product removed by administrator."));
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryDto>>> categories() {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.getAllCategories()));
    }

    @PostMapping("/categories")
    public ResponseEntity<ApiResponse<CategoryDto>> createCategory(@Valid @RequestBody CategoryDto.SaveRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Category created.", categoryService.createCategory(req)));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<CategoryDto>> updateCategory(
            @PathVariable Long id, @Valid @RequestBody CategoryDto.SaveRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Category updated.", categoryService.updateCategory(id, req)));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.ok(ApiResponse.okMessage("Category deleted."));
    }

    @GetMapping("/exchanges")
    public ResponseEntity<ApiResponse<PageResponse<ExchangeDto>>> exchanges(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ExchangeStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.listExchanges(q, status, page, size)));
    }

    @PutMapping("/exchanges/{id}/cancel")
    public ResponseEntity<ApiResponse<ExchangeDto>> cancelExchange(@PathVariable Long id) {
        Long adminId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Exchange cancelled.", exchangeService.cancelExchange(id, adminId, true, "Cancelled by admin")));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<PageResponse<ReportDtos.ReportDto>>> reports(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getReports(status, page, size)));
    }

    @PutMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<ReportDtos.ReportDto>> resolveReport(
            @PathVariable Long id, @Valid @RequestBody ReportDtos.ResolveReportRequest req) {
        Long adminId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Report updated.", reportService.resolveReport(id, adminId, req)));
    }

    @GetMapping("/reviews")
    public ResponseEntity<ApiResponse<PageResponse<ReviewDtos.ReviewDto>>> reviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.listReviews(page, size)));
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteReview(@PathVariable Long id) {
        adminService.deleteReview(id);
        return ResponseEntity.ok(ApiResponse.okMessage("Review deleted."));
    }
}
