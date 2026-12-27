package com.swapkart.mapper;

import com.swapkart.dto.category.CategoryDto;
import com.swapkart.dto.exchange.ExchangeDto;
import com.swapkart.dto.message.MessageDtos;
import com.swapkart.dto.notification.NotificationDto;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.dto.user.UserProfileDto;
import com.swapkart.dto.user.UserPublicDto;
import com.swapkart.entity.*;
import com.swapkart.enums.CashDirection;
import com.swapkart.enums.OfferItemSide;
import com.swapkart.util.GeoUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
public class DtoMapper {

    public UserProfileDto toUserProfile(User user) {
        return UserProfileDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .profileImageUrl(user.getProfileImageUrl())
                .bio(user.getBio())
                .locationName(user.getLocationName())
                .city(user.getCity())
                .state(user.getState())
                .latitude(user.getLatitude())
                .longitude(user.getLongitude())
                .role(user.getRole())
                .accountStatus(user.getAccountStatus())
                .averageRating(user.getAverageRating() == null ? BigDecimal.ZERO : user.getAverageRating())
                .reviewCount(user.getReviewCount() == null ? 0 : user.getReviewCount())
                .completedExchangesCount(user.getCompletedExchangesCount() == null ? 0 : user.getCompletedExchangesCount())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public UserPublicDto toUserPublic(User user) {
        if (user == null) return null;
        return UserPublicDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .profileImageUrl(user.getProfileImageUrl())
                .bio(user.getBio())
                .city(user.getCity())
                .state(user.getState())
                .averageRating(user.getAverageRating() == null ? BigDecimal.ZERO : user.getAverageRating())
                .reviewCount(user.getReviewCount() == null ? 0 : user.getReviewCount())
                .completedExchangesCount(user.getCompletedExchangesCount() == null ? 0 : user.getCompletedExchangesCount())
                .memberSince(user.getCreatedAt())
                .build();
    }

    public CategoryDto toCategoryDto(Category c, long productCount) {
        return CategoryDto.builder()
                .id(c.getId())
                .name(c.getName())
                .slug(c.getSlug())
                .description(c.getDescription())
                .iconClass(c.getIconClass())
                .active(c.isActive())
                .displayOrder(c.getDisplayOrder())
                .productCount(productCount)
                .build();
    }

    public ProductDto toProductDto(Product p, Double viewerLat, Double viewerLon) {
        Double dist = GeoUtils.calculateDistanceKm(viewerLat, viewerLon, p.getLatitude(), p.getLongitude());
        List<ProductDto.ProductImageDto> imgs = p.getImages() == null ? List.of() :
                p.getImages().stream()
                        .sorted(Comparator.comparing(ProductImage::getDisplayOrder).thenComparing(ProductImage::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(img -> ProductDto.ProductImageDto.builder()
                                .id(img.getId())
                                .imageUrl(img.getImageUrl())
                                .primaryImage(img.isPrimaryImage())
                                .displayOrder(img.getDisplayOrder())
                                .build())
                        .toList();
        return ProductDto.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .estimatedValue(p.getEstimatedValue())
                .condition(p.getCondition())
                .conditionDisplay(p.getCondition() != null ? p.getCondition().getDisplayName() : "")
                .status(p.getStatus())
                .statusDisplay(p.getStatus() != null ? p.getStatus().getDisplayName() : "")
                .categoryId(p.getCategory() != null ? p.getCategory().getId() : null)
                .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                .categorySlug(p.getCategory() != null ? p.getCategory().getSlug() : null)
                .preferredCategoryId(p.getPreferredCategory() != null ? p.getPreferredCategory().getId() : null)
                .preferredCategoryName(p.getPreferredCategory() != null ? p.getPreferredCategory().getName() : null)
                .preferredExchangeItems(p.getPreferredExchangeItems())
                .locationName(p.getLocationName())
                .city(p.getCity())
                .state(p.getState())
                // Expose only approximate coordinates publicly to protect privacy
                .approximateLatitude(GeoUtils.approximateCoordinate(p.getLatitude()))
                .approximateLongitude(GeoUtils.approximateCoordinate(p.getLongitude()))
                .distanceKm(dist)
                .featured(p.isFeatured())
                .viewCount(p.getViewCount() == null ? 0L : p.getViewCount())
                .primaryImageUrl(p.getPrimaryImageUrl())
                .images(imgs)
                .owner(toUserPublic(p.getOwner()))
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    public ExchangeDto toExchangeDto(ExchangeRequest e, Long viewerId, boolean viewerAlreadyReviewed) {
        boolean isRequester = viewerId != null && e.getRequester().getId().equals(viewerId);
        List<ExchangeDto.ItemSummary> offered = e.getOfferedItems().stream()
                .map(i -> toItemSummary(i.getProduct(), i.getSnapshotName(), i.getSnapshotValue()))
                .toList();
        List<ExchangeDto.ItemSummary> requested = e.getRequestedItems().stream()
                .map(i -> toItemSummary(i.getProduct(), i.getSnapshotName(), i.getSnapshotValue()))
                .toList();
        List<ExchangeDto.OfferDto> offerDtos = e.getOffers().stream()
                .sorted(Comparator.comparing(ExchangeOffer::getOfferNumber))
                .map(this::toOfferDto)
                .toList();

        ExchangeOffer currentOffer = offerDtos.isEmpty() ? null :
                e.getOffers().stream()
                        .filter(o -> o.getId().equals(e.getCurrentOfferId()))
                        .findFirst()
                        .orElse(e.getOffers().get(e.getOffers().size() - 1));

        Long currentProposerId = currentOffer != null ? currentOffer.getProposer().getId() : e.getRequester().getId();
        boolean isNegotiable = e.getStatus() == com.swapkart.enums.ExchangeStatus.REQUESTED
                || e.getStatus() == com.swapkart.enums.ExchangeStatus.NEGOTIATING;
        boolean canRespond = viewerId != null && e.isParticipant(viewerId) && isNegotiable && !viewerId.equals(currentProposerId);
        boolean canConfirm = viewerId != null && e.isParticipant(viewerId)
                && (e.getStatus() == com.swapkart.enums.ExchangeStatus.AGREED
                || e.getStatus() == com.swapkart.enums.ExchangeStatus.MEETING_ARRANGED)
                && ((isRequester && !e.isRequesterConfirmed()) || (!isRequester && !e.isReceiverConfirmed()));

        String typeLabel = offered.size() + " item" + (offered.size() == 1 ? "" : "s")
                + " ↔ " + requested.size() + " item" + (requested.size() == 1 ? "" : "s");

        return ExchangeDto.builder()
                .id(e.getId())
                .referenceCode(e.getReferenceCode())
                .requester(toUserPublic(e.getRequester()))
                .receiver(toUserPublic(e.getReceiver()))
                .status(e.getStatus())
                .statusDisplay(e.getStatus().getDisplayName())
                .cashDirection(e.getCashDirection())
                .cashAmount(e.getCashAmount())
                .totalOfferedValue(e.getTotalOfferedValue())
                .totalRequestedValue(e.getTotalRequestedValue())
                .cashSummaryForViewer(buildCashSummary(e.getCashDirection(), e.getCashAmount(), e.getRequester().getFullName(), e.getReceiver().getFullName(), viewerId, e.getRequester().getId()))
                .exchangeTypeLabel(typeLabel)
                .initialMessage(e.getInitialMessage())
                .finalAgreedTerms(e.getFinalAgreedTerms())
                .currentOfferId(e.getCurrentOfferId())
                .currentOfferProposerId(currentProposerId)
                .meetingLocationName(e.getMeetingLocationName())
                .meetingLatitude(e.getMeetingLatitude())
                .meetingLongitude(e.getMeetingLongitude())
                .meetingTime(e.getMeetingTime())
                .meetingNotes(e.getMeetingNotes())
                .requesterConfirmed(e.isRequesterConfirmed())
                .requesterConfirmedAt(e.getRequesterConfirmedAt())
                .receiverConfirmed(e.isReceiverConfirmed())
                .receiverConfirmedAt(e.getReceiverConfirmedAt())
                .agreedAt(e.getAgreedAt())
                .completedAt(e.getCompletedAt())
                .cancelledAt(e.getCancelledAt())
                .cancellationReason(e.getCancellationReason())
                .disputeReason(e.getDisputeReason())
                .offeredItems(offered)
                .requestedItems(requested)
                .offers(offerDtos)
                .viewerIsRequester(isRequester)
                .viewerCanAccept(canRespond)
                .viewerCanCounter(canRespond)
                .viewerCanConfirmComplete(canConfirm)
                .viewerAlreadyReviewed(viewerAlreadyReviewed)
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private ExchangeDto.ItemSummary toItemSummary(Product p, String snapshotName, BigDecimal snapshotValue) {
        return ExchangeDto.ItemSummary.builder()
                .productId(p != null ? p.getId() : null)
                .name(snapshotName != null ? snapshotName : (p != null ? p.getName() : "Removed product"))
                .estimatedValue(snapshotValue != null ? snapshotValue : (p != null ? p.getEstimatedValue() : BigDecimal.ZERO))
                .primaryImageUrl(p != null ? p.getPrimaryImageUrl() : null)
                .status(p != null && p.getStatus() != null ? p.getStatus().name() : "")
                .categoryName(p != null && p.getCategory() != null ? p.getCategory().getName() : "")
                .conditionDisplay(p != null && p.getCondition() != null ? p.getCondition().getDisplayName() : "")
                .build();
    }

    private ExchangeDto.OfferDto toOfferDto(ExchangeOffer o) {
        List<ExchangeDto.ItemSummary> offered = o.getItems().stream()
                .filter(i -> i.getSide() == OfferItemSide.OFFERED)
                .map(i -> toItemSummary(i.getProduct(), i.getSnapshotName(), i.getSnapshotValue()))
                .toList();
        List<ExchangeDto.ItemSummary> requested = o.getItems().stream()
                .filter(i -> i.getSide() == OfferItemSide.REQUESTED)
                .map(i -> toItemSummary(i.getProduct(), i.getSnapshotName(), i.getSnapshotValue()))
                .toList();
        return ExchangeDto.OfferDto.builder()
                .id(o.getId())
                .offerNumber(o.getOfferNumber())
                .proposerId(o.getProposer().getId())
                .proposerName(o.getProposer().getFullName())
                .cashDirection(o.getCashDirection())
                .cashAmount(o.getCashAmount())
                .totalOfferedValue(o.getTotalOfferedValue())
                .totalRequestedValue(o.getTotalRequestedValue())
                .message(o.getMessage())
                .accepted(o.isAccepted())
                .superseded(o.isSuperseded())
                .offeredItems(offered)
                .requestedItems(requested)
                .createdAt(o.getCreatedAt())
                .build();
    }

    public static String buildCashSummary(CashDirection dir, BigDecimal amount, String requesterName, String receiverName, Long viewerId, Long requesterId) {
        if (dir == null || dir == CashDirection.NONE || amount == null || amount.compareTo(BigDecimal.ZERO) == 0) {
            return "Direct product swap (no additional cash)";
        }
        String formatted = formatCurrency(amount);
        if (viewerId != null) {
            boolean viewerIsRequester = viewerId.equals(requesterId);
            if (dir == CashDirection.PAY) {
                return viewerIsRequester ? "You pay " + formatted + " extra" : "You receive " + formatted + " extra";
            } else {
                return viewerIsRequester ? "You receive " + formatted + " extra" : "You pay " + formatted + " extra";
            }
        }
        return dir == CashDirection.PAY
                ? requesterName + " pays " + formatted + " to " + receiverName
                : receiverName + " pays " + formatted + " to " + requesterName;
    }

    public static String formatCurrency(BigDecimal amount) {
        if (amount == null) return "₹0.00";
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));
        nf.setMinimumFractionDigits(0);
        nf.setMaximumFractionDigits(2);
        return "₹" + nf.format(amount);
    }

    public MessageDtos.MessageDto toMessageDto(Message m) {
        return MessageDtos.MessageDto.builder()
                .id(m.getId())
                .conversationKey(m.getConversationKey())
                .exchangeId(m.getExchangeRequest() != null ? m.getExchangeRequest().getId() : null)
                .exchangeReferenceCode(m.getExchangeRequest() != null ? m.getExchangeRequest().getReferenceCode() : null)
                .senderId(m.getSender().getId())
                .senderName(m.getSender().getFullName())
                .senderImageUrl(m.getSender().getProfileImageUrl())
                .recipientId(m.getRecipient().getId())
                .recipientName(m.getRecipient().getFullName())
                .content(m.getContent())
                .read(m.isRead())
                .createdAt(m.getCreatedAt())
                .build();
    }

    public NotificationDto toNotificationDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId())
                .type(n.getType())
                .title(n.getTitle())
                .message(n.getMessage())
                .referenceUrl(n.getReferenceUrl())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }

    public ReviewDtos.ReviewDto toReviewDto(Review r) {
        return ReviewDtos.ReviewDto.builder()
                .id(r.getId())
                .exchangeId(r.getExchangeRequest().getId())
                .exchangeReferenceCode(r.getExchangeRequest().getReferenceCode())
                .reviewerId(r.getReviewer().getId())
                .reviewerName(r.getReviewer().getFullName())
                .reviewerImageUrl(r.getReviewer().getProfileImageUrl())
                .revieweeId(r.getReviewee().getId())
                .revieweeName(r.getReviewee().getFullName())
                .rating(r.getRating())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
