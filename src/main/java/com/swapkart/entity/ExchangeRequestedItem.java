package com.swapkart.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "exchange_requested_items",
        uniqueConstraints = @UniqueConstraint(name = "uk_ereq_exchange_product", columnNames = {"exchange_request_id", "product_id"}),
        indexes = {
                @Index(name = "idx_ereq_exchange", columnList = "exchange_request_id"),
                @Index(name = "idx_ereq_product", columnList = "product_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeRequestedItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exchange_request_id", nullable = false)
    private ExchangeRequest exchangeRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "snapshot_name", nullable = false, length = 160)
    private String snapshotName;

    @Column(name = "snapshot_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal snapshotValue;
}
