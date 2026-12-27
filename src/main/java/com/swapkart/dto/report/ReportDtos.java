package com.swapkart.dto.report;

import com.swapkart.enums.ReportStatus;
import com.swapkart.enums.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

public class ReportDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportDto {
        private Long id;
        private Long reporterId;
        private String reporterName;
        private ReportTargetType targetType;
        private Long targetId;
        private String targetSummary;
        private String reason;
        private String description;
        private ReportStatus status;
        private String adminNotes;
        private String resolvedByName;
        private Instant resolvedAt;
        private Instant createdAt;
    }

    @Data
    public static class CreateReportRequest {
        @NotNull(message = "Target type is required")
        private ReportTargetType targetType;

        @NotNull(message = "Target ID is required")
        private Long targetId;

        @NotBlank(message = "Reason is required")
        @Size(max = 180)
        private String reason;

        @Size(max = 2000)
        private String description;
    }

    @Data
    public static class ResolveReportRequest {
        @NotNull
        private ReportStatus status;

        @Size(max = 2000)
        private String adminNotes;
    }
}
