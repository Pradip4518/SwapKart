package com.swapkart.entity;

import com.swapkart.enums.CashDirection;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exchange_offers", indexes = {
        @Index(name = "idx_offer_exchange", columnList = "exchange_request_id"),
        @Index(name = "idx_offer_proposer", columnList = "proposer_id")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exchange_request_id", nullable = false)
    private ExchangeRequest exchangeRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proposer_id", nullable = false)
    private User proposer;

    @Column(name = "offer_number", nullable = false)
    private Integer offerNumber;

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

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    @Builder.Default
    private boolean accepted = false;

    @Column(name = "superseded", nullable = false)
    @Builder.Default
    private boolean superseded = false;

    @OneToMany(mappedBy = "exchangeOffer", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ExchangeOfferItem> items = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
