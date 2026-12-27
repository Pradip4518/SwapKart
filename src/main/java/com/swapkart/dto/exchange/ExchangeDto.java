package com.swapkart.dto.exchange;

import com.swapkart.dto.user.UserPublicDto;
import com.swapkart.enums.CashDirection;
import com.swapkart.enums.ExchangeStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeDto {
    private Long id;
    private String referenceCode;
    private UserPublicDto requester;
    private UserPublicDto receiver;
    private ExchangeStatus status;
    private String statusDisplay;
    private CashDirection cashDirection;
    private BigDecimal cashAmount;
    private BigDecimal totalOfferedValue;
    private BigDecimal totalRequestedValue;
    private String cashSummaryForViewer;
    private String exchangeTypeLabel;
    private String initialMessage;
    private String finalAgreedTerms;
    private Long currentOfferId;
    private Long currentOfferProposerId;
    private String meetingLocationName;
    private Double meetingLatitude;
    private Double meetingLongitude;
    private Instant meetingTime;
    private String meetingNotes;
    private boolean requesterConfirmed;
    private Instant requesterConfirmedAt;
    private boolean receiverConfirmed;
    private Instant receiverConfirmedAt;
    private Instant agreedAt;
    private Instant completedAt;
    private Instant cancelledAt;
    private String cancellationReason;
    private String disputeReason;
    private List<ItemSummary> offeredItems;
    private List<ItemSummary> requestedItems;
    private List<OfferDto> offers;
    private boolean viewerIsRequester;
    private boolean viewerCanAccept;
    private boolean viewerCanCounter;
    private boolean viewerCanConfirmComplete;
    private boolean viewerAlreadyReviewed;
    private Instant createdAt;
    private Instant updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemSummary {
        private Long productId;
        private String name;
        private BigDecimal estimatedValue;
        private String primaryImageUrl;
        private String status;
        private String categoryName;
        private String conditionDisplay;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OfferDto {
        private Long id;
        private Integer offerNumber;
        private Long proposerId;
        private String proposerName;
        private CashDirection cashDirection;
        private BigDecimal cashAmount;
        private BigDecimal totalOfferedValue;
        private BigDecimal totalRequestedValue;
        private String message;
        private boolean accepted;
        private boolean superseded;
        private List<ItemSummary> offeredItems;
        private List<ItemSummary> requestedItems;
        private Instant createdAt;
    }
}
