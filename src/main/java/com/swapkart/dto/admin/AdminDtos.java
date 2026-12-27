package com.swapkart.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

public class AdminDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminDashboardDto {
        private long totalUsers;
        private long activeUsers;
        private long suspendedUsers;
        private long totalProducts;
        private long availableProducts;
        private long reservedProducts;
        private long exchangedProducts;
        private long totalExchanges;
        private long pendingExchanges;
        private long completedExchanges;
        private long disputedExchanges;
        private long openReports;
        private long totalReviews;
        private long totalCategories;
        private Map<String, Long> productsByCategory;
        private Map<String, Long> exchangesByStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserDashboardDto {
        private long totalProducts;
        private long availableProducts;
        private long reservedProducts;
        private long exchangedProducts;
        private long activeExchanges;
        private long pendingRequests;
        private long completedExchanges;
        private long rejectedRequests;
        private long unreadNotifications;
        private long unreadMessages;
    }
}
