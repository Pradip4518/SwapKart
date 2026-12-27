package com.swapkart.entity;

import com.swapkart.enums.OfferItemSide;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "exchange_offer_items", indexes = {
        @Index(name = "idx_offer_item_offer", columnList = "exchange_offer_id"),
        @Index(name = "idx_offer_item_product", columnList = "product_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeOfferItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exchange_offer_id", nullable = false)
    private ExchangeOffer exchangeOffer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private OfferItemSide side;

    @Column(name = "snapshot_name", nullable = false, length = 160)
    private String snapshotName;

    @Column(name = "snapshot_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal snapshotValue;
}
