package com.swapkart.entity;

import com.swapkart.enums.CashDirection;
import com.swapkart.enums.ExchangeStatus;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exchange_requests", indexes = {
        @Index(name = "idx_exchange_requester", columnList = "requester_id"),
        @Index(name = "idx_exchange_receiver", columnList = "receiver_id"),
        @Index(name = "idx_exchange_status", columnList = "status"),
        @Index(name = "idx_exchange_created", columnList = "created_at")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference_code", nullable = false, unique = true, length = 32)
    private String referenceCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private ExchangeStatus status = ExchangeStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "cash_direction", nullable = false, length = 15)
    @Builder.Default
    private CashDirection cashDirection = CashDirection.NONE;

    @Column(name = "cash_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cashAmount = BigDecimal.ZERO;

    @Column(name = "total_offered_value", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalOfferedValue = BigDecimal.ZERO;

    @Column(name = "total_requested_value", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalRequestedValue = BigDecimal.ZERO;

    @Column(name = "initial_message", columnDefinition = "TEXT")
    private String initialMessage;

    @Column(name = "final_agreed_terms", columnDefinition = "TEXT")
    private String finalAgreedTerms;

    @Column(name = "current_offer_id")
    private Long currentOfferId;

    @Column(name = "meeting_location_name", length = 255)
    private String meetingLocationName;

    @Column(name = "meeting_latitude")
    private Double meetingLatitude;

    @Column(name = "meeting_longitude")
    private Double meetingLongitude;

    @Column(name = "meeting_time")
    private Instant meetingTime;

    @Column(name = "meeting_notes", length = 500)
    private String meetingNotes;

    @Column(name = "requester_confirmed", nullable = false)
    @Builder.Default
    private boolean requesterConfirmed = false;

    @Column(name = "requester_confirmed_at")
    private Instant requesterConfirmedAt;

    @Column(name = "receiver_confirmed", nullable = false)
    @Builder.Default
    private boolean receiverConfirmed = false;

    @Column(name = "receiver_confirmed_at")
    private Instant receiverConfirmedAt;

    @Column(name = "agreed_at")
    private Instant agreedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "dispute_reason", columnDefinition = "TEXT")
    private String disputeReason;

    @OneToMany(mappedBy = "exchangeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ExchangeRequestItem> offeredItems = new ArrayList<>();

    @OneToMany(mappedBy = "exchangeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ExchangeRequestedItem> requestedItems = new ArrayList<>();

    @OneToMany(mappedBy = "exchangeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("offerNumber ASC")
    @Builder.Default
    private List<ExchangeOffer> offers = new ArrayList<>();

    @Version
    @Builder.Default
    private Long version = 0L;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    public boolean isParticipant(Long userId) {
        if (userId == null) return false;
        return (requester != null && userId.equals(requester.getId()))
                || (receiver != null && userId.equals(receiver.getId()));
    }
}
