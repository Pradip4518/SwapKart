package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.ContactRequest;
import com.swapkart.dto.report.ReportDtos;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.entity.ContactInquiry;
import com.swapkart.repository.ContactInquiryRepository;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.ReportService;
import com.swapkart.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Reviews, Reports & Contact")
public class CommunityRestController {

    private final ReviewService reviewService;
    private final ReportService reportService;
    private final ContactInquiryRepository contactInquiryRepository;

    @PostMapping("/reviews")
    public ResponseEntity<ApiResponse<ReviewDtos.ReviewDto>> createReview(
            @Valid @RequestBody ReviewDtos.CreateReviewRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Review submitted successfully.", reviewService.createReview(userId, request)));
    }

    @PostMapping("/reports")
    public ResponseEntity<ApiResponse<ReportDtos.ReportDto>> createReport(
            @Valid @RequestBody ReportDtos.CreateReportRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Report submitted. Our team will review it.", reportService.createReport(userId, request)));
    }

    @PostMapping("/contact")
    public ResponseEntity<ApiResponse<Void>> submitContact(@Valid @RequestBody ContactRequest request) {
        contactInquiryRepository.save(ContactInquiry.builder()
                .name(request.getName().trim())
                .email(request.getEmail().trim())
                .subject(request.getSubject().trim())
                .message(request.getMessage().trim())
                .build());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.okMessage("Thank you! Your message has been received."));
    }
}
