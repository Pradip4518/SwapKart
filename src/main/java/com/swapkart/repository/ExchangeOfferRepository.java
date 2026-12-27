package com.swapkart.repository;

import com.swapkart.entity.ExchangeOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExchangeOfferRepository extends JpaRepository<ExchangeOffer, Long> {

    List<ExchangeOffer> findByExchangeRequestIdOrderByOfferNumberAsc(Long exchangeRequestId);

    Optional<ExchangeOffer> findTopByExchangeRequestIdOrderByOfferNumberDesc(Long exchangeRequestId);

    List<ExchangeOffer> findByProposerIdOrderByCreatedAtDesc(Long proposerId);
}
