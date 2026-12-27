package com.swapkart.dto.exchange;

import com.swapkart.enums.CashDirection;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class ExchangeRequests {

    @Data
    public static class CreateExchangeRequest {
        @NotEmpty(message = "Select at least one product to offer")
        private List<Long> offeredProductIds;

        @NotEmpty(message = "Select at least one product to request")
        private List<Long> requestedProductIds;

        @NotNull(message = "Cash direction is required")
        private CashDirection cashDirection = CashDirection.NONE;

        @DecimalMin(value = "0.00", message = "Cash amount cannot be negative")
        @DecimalMax(value = "99999999.99", message = "Cash amount is too large")
        private BigDecimal cashAmount = BigDecimal.ZERO;

        @Size(max = 2000, message = "Message is too long")
        private String message;
    }

    @Data
    public static class CounterOfferRequest {
        private List<Long> offeredProductIds;
        private List<Long> requestedProductIds;

        @NotNull(message = "Cash direction is required")
        private CashDirection cashDirection = CashDirection.NONE;

        @DecimalMin(value = "0.00", message = "Cash amount cannot be negative")
        @DecimalMax(value = "99999999.99", message = "Cash amount is too large")
        private BigDecimal cashAmount = BigDecimal.ZERO;

        @Size(max = 2000, message = "Message is too long")
        private String message;
    }

    @Data
    public static class ArrangeMeetingRequest {
        @NotBlank(message = "Meeting location is required")
        @Size(max = 255)
        private String meetingLocationName;

        private Double meetingLatitude;
        private Double meetingLongitude;

        @NotNull(message = "Meeting date and time is required")
        private Instant meetingTime;

        @Size(max = 500)
        private String meetingNotes;
    }

    @Data
    public static class ReasonRequest {
        @Size(max = 500)
        private String reason;
    }
}
