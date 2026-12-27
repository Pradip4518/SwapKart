package com.swapkart.service;

import com.swapkart.dto.matching.ProductMatchDto;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.entity.Product;
import com.swapkart.entity.User;
import com.swapkart.enums.ProductStatus;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.ProductRepository;
import com.swapkart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MatchingService {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;

    /**
     * Rule-based smart product matching engine:
     * Scores candidate products based on reciprocal desires, category compatibility,
     * estimated value similarity, proximity, and condition.
     */
    @Transactional(readOnly = true)
    public List<ProductMatchDto> findMatchesForUser(Long userId, int limit) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return List.of();
        }
        List<Product> myProducts = productRepository.findByOwnerIdAndStatusOrderByCreatedAtDesc(userId, ProductStatus.AVAILABLE);
        if (myProducts.isEmpty()) {
            return List.of();
        }
        List<Product> candidates = productRepository.findCandidateMatches(userId, PageRequest.of(0, 150));
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<ProductMatchDto> scored = new ArrayList<>();
        for (Product candidate : candidates) {
            BestMatch best = evaluateAgainstUserListings(myProducts, candidate, user);
            if (best != null && best.score() >= 25) {
                ProductDto dto = dtoMapper.toProductDto(candidate, user.getLatitude(), user.getLongitude());
                scored.add(ProductMatchDto.builder()
                        .product(dto)
                        .matchedWithMyProductId(best.myProduct().getId())
                        .matchedWithMyProductName(best.myProduct().getName())
                        .matchScore(Math.min(100, best.score()))
                        .reasons(best.reasons())
                        .build());
            }
        }

        return scored.stream()
                .sorted(Comparator.comparingInt(ProductMatchDto::getMatchScore).reversed())
                .limit(Math.max(1, limit))
                .toList();
    }

    private BestMatch evaluateAgainstUserListings(List<Product> myProducts, Product candidate, User viewer) {
        BestMatch best = null;
        for (Product mine : myProducts) {
            int score = 0;
            List<String> reasons = new ArrayList<>();

            // 1. Does the candidate match what I want?
            boolean iWantCandidate = textMatches(mine.getPreferredExchangeItems(), candidate.getName())
                    || textMatches(mine.getPreferredExchangeItems(), candidate.getCategory().getName())
                    || (mine.getPreferredCategory() != null && mine.getPreferredCategory().getId().equals(candidate.getCategory().getId()));

            // 2. Does the candidate's owner want what I own?
            boolean theyWantMine = textMatches(candidate.getPreferredExchangeItems(), mine.getName())
                    || textMatches(candidate.getPreferredExchangeItems(), mine.getCategory().getName())
                    || (candidate.getPreferredCategory() != null && candidate.getPreferredCategory().getId().equals(mine.getCategory().getId()));

            if (iWantCandidate && theyWantMine) {
                score += 45;
                reasons.add("Reciprocal swap! Matches your desired product and they want yours");
            } else if (iWantCandidate) {
                score += 28;
                reasons.add("Matches your desired product");
            } else if (theyWantMine) {
                score += 22;
                reasons.add("Compatible exchange preference");
            }

            // 3. Similar estimated value check
            BigDecimal diffRatio = calculateValueDiffRatio(mine.getEstimatedValue(), candidate.getEstimatedValue());
            if (diffRatio.compareTo(new BigDecimal("0.15")) <= 0) {
                score += 25;
                reasons.add("Very similar estimated value");
            } else if (diffRatio.compareTo(new BigDecimal("0.30")) <= 0) {
                score += 18;
                reasons.add("Similar estimated value");
            } else if (diffRatio.compareTo(new BigDecimal("0.50")) <= 0) {
                score += 8;
            }

            // 4. Geographic proximity bonus
            Double refLat = mine.getLatitude() != null ? mine.getLatitude() : viewer.getLatitude();
            Double refLon = mine.getLongitude() != null ? mine.getLongitude() : viewer.getLongitude();
            Double dist = com.swapkart.util.GeoUtils.calculateDistanceKm(refLat, refLon, candidate.getLatitude(), candidate.getLongitude());
            if (dist != null) {
                if (dist <= 5.0) {
                    score += 20;
                    reasons.add("Available very nearby (" + dist + " km)");
                } else if (dist <= 15.0) {
                    score += 15;
                    reasons.add("Available nearby (" + dist + " km)");
                } else if (dist <= 35.0) {
                    score += 8;
                }
            } else if (mine.getCity() != null && candidate.getCity() != null && mine.getCity().equalsIgnoreCase(candidate.getCity())) {
                score += 12;
                reasons.add("Available in your city (" + candidate.getCity() + ")");
            }

            // 5. Same category / good condition mild tie-breaker
            if (candidate.getCondition() == com.swapkart.enums.ProductCondition.NEW
                    || candidate.getCondition() == com.swapkart.enums.ProductCondition.LIKE_NEW) {
                score += 5;
            }

            if (best == null || score > best.score()) {
                best = new BestMatch(mine, score, reasons);
            }
        }
        return best;
    }

    private boolean textMatches(String preferenceText, String targetText) {
        if (preferenceText == null || preferenceText.isBlank() || targetText == null || targetText.isBlank()) {
            return false;
        }
        String prefLower = preferenceText.toLowerCase(Locale.ROOT);
        String targetLower = targetText.toLowerCase(Locale.ROOT);
        if (prefLower.contains(targetLower)) {
            return true;
        }
        // Check individual meaningful words (>= 3 chars)
        String[] tokens = targetLower.split("[^a-z0-9]+");
        Set<String> stopWords = Set.of("the", "and", "for", "with", "new", "good", "used", "old", "pro", "plus", "mini", "max", "air");
        for (String token : tokens) {
            if (token.length() >= 3 && !stopWords.contains(token) && prefLower.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private BigDecimal calculateValueDiffRatio(BigDecimal a, BigDecimal b) {
        if (a == null || b == null || a.compareTo(BigDecimal.ZERO) <= 0 || b.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }
        BigDecimal maxVal = a.max(b);
        return a.subtract(b).abs().divide(maxVal, 4, RoundingMode.HALF_UP);
    }

    private record BestMatch(Product myProduct, int score, List<String> reasons) {
    }
}
