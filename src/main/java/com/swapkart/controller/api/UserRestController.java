package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.dto.user.UpdateProfileRequest;
import com.swapkart.dto.user.UserProfileDto;
import com.swapkart.dto.user.UserPublicDto;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.ReviewService;
import com.swapkart.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users")
public class UserRestController {

    private final UserService userService;
    private final ReviewService reviewService;

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> getProfile() {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(userService.getProfile(userId)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully.", userService.updateProfile(userId, request)));
    }

    @PostMapping(value = "/profile/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UserProfileDto>> uploadProfileImage(@RequestParam("file") MultipartFile file) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Profile photo updated.", userService.updateProfileImage(userId, file)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserPublicDto>> getPublicUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getPublicProfile(id)));
    }

    @GetMapping("/{id}/reviews")
    public ResponseEntity<ApiResponse<List<ReviewDtos.ReviewDto>>> getUserReviews(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(reviewService.getReviewsForUser(id)));
    }
}
