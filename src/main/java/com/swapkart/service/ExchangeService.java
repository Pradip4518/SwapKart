package com.swapkart.service;

import com.swapkart.dto.PageResponse;
import com.swapkart.dto.exchange.ExchangeDto;
import com.swapkart.dto.exchange.ExchangeRequests;
import com.swapkart.entity.*;
import com.swapkart.enums.*;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ConflictException;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeService {

    private static final EnumSet<ExchangeStatus> ACTIVE_RESERVATION_STATUSES = EnumSet.of(
            ExchangeStatus.AGREED, ExchangeStatus.MEETING_ARRANGED, ExchangeStatus.DISPUTED);

    private static final EnumSet<ExchangeStatus> PENDING_STATUSES = EnumSet.of(
            ExchangeStatus.REQUESTED, ExchangeStatus.NEGOTIATING);

    private final ExchangeRequestRepository exchangeRepository;
    private final ExchangeOfferRepository offerRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationService notificationService;
    private final DtoMapper dtoMapper;

    @Transactional
    public ExchangeDto createExchange(Long requesterId, ExchangeRequests.CreateExchangeRequest req) {
        Set<Long> offeredIds = sanitizeUniqueIds(req.getOfferedProductIds(), "offered");
        Set<Long> requestedIds = sanitizeUniqueIds(req.getRequestedProductIds(), "requested");

        Set<Long> overlap = new HashSet<>(offeredIds);
        overlap.retainAll(requestedIds);
        if (!overlap.isEmpty()) {
            throw new BadRequestException("The same product cannot be both offered and requested in one exchange.");
        }

        // Lock all involved products in deterministic ascending ID order to prevent deadlocks & races
        Set<Long> allIds = new TreeSet<>();
        allIds.addAll(offeredIds);
        allIds.addAll(requestedIds);
        List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(allIds);
        if (lockedProducts.size() != allIds.size()) {
            throw new ResourceNotFoundException("One or more selected products were not found.");
        }

        Map<Long, Product> productMap = lockedProducts.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        User requester = userRepository.findById(requesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Requester account not found."));

        List<Product> offeredProducts = offeredIds.stream().map(productMap::get).toList();
        List<Product> requestedProducts = requestedIds.stream().map(productMap::get).toList();

        // Validate ownership and availability on offered side
        for (Product p : offeredProducts) {
            if (!p.getOwner().getId().equals(requesterId)) {
                throw new ForbiddenException("You can only offer your own products: " + p.getName());
            }
            if (p.getStatus() != ProductStatus.AVAILABLE) {
                throw new ConflictException("Offered product is not available: " + p.getName());
            }
        }

        // Validate single counterparty and availability on requested side
        User receiver = null;
        for (Product p : requestedProducts) {
            if (p.getOwner().getId().equals(requesterId)) {
                throw new BadRequestException("You cannot exchange your own product with yourself.");
            }
            if (p.getOwner().getAccountStatus() != AccountStatus.ACTIVE) {
                throw new BadRequestException("The owner of '" + p.getName() + "' is currently unavailable.");
            }
            if (p.getStatus() != ProductStatus.AVAILABLE) {
                throw new ConflictException("Requested product is not available: " + p.getName());
            }
            if (receiver == null) {
                receiver = p.getOwner();
            } else if (!receiver.getId().equals(p.getOwner().getId())) {
                throw new BadRequestException("All requested products in a single exchange must belong to the same owner.");
            }
        }

        // Ensure none of the products are already locked in an agreed/meeting-arranged exchange
        ensureNoActiveReservationConflict(allIds, null);

        BigDecimal totalOffered = sumValues(offeredProducts);
        BigDecimal totalRequested = sumValues(requestedProducts);
        CashAdjustment cash = normalizeCash(req.getCashDirection(), req.getCashAmount());

        ExchangeRequest exchange = ExchangeRequest.builder()
                .referenceCode(generateReferenceCode())
                .requester(requester)
                .receiver(receiver)
                .status(ExchangeStatus.REQUESTED)
                .cashDirection(cash.direction())
                .cashAmount(cash.amount())
                .totalOfferedValue(totalOffered)
                .totalRequestedValue(totalRequested)
                .initialMessage(trimToNull(req.getMessage()))
                .build();

        for (Product p : offeredProducts) {
            exchange.getOfferedItems().add(ExchangeRequestItem.builder()
                    .exchangeRequest(exchange)
                    .product(p)
                    .snapshotName(p.getName())
                    .snapshotValue(p.getEstimatedValue())
                    .build());
        }
        for (Product p : requestedProducts) {
            exchange.getRequestedItems().add(ExchangeRequestedItem.builder()
                    .exchangeRequest(exchange)
                    .product(p)
                    .snapshotName(p.getName())
                    .snapshotValue(p.getEstimatedValue())
                    .build());
        }

        exchange = exchangeRepository.save(exchange);

        // Save Offer #1 as immutable history record
        ExchangeOffer initialOffer = saveOffer(exchange, requester, 1, offeredProducts, requestedProducts,
                totalOffered, totalRequested, cash.direction(), cash.amount(), trimToNull(req.getMessage()));
        exchange.setCurrentOfferId(initialOffer.getId());
        exchange.getOffers().add(initialOffer);
        exchange = exchangeRepository.save(exchange);

        String itemSummary = offeredProducts.size() + " item" + (offeredProducts.size() == 1 ? "" : "s")
                + " for " + requestedProducts.size() + " item" + (requestedProducts.size() == 1 ? "" : "s");
        notificationService.create(
                receiver,
                NotificationType.EXCHANGE_REQUEST,
                "New exchange request (" + exchange.getReferenceCode() + ")",
                requester.getFullName() + " proposed swapping " + itemSummary + ".",
                "/exchanges/" + exchange.getId()
        );

        log.info("Created exchange {} between requester={} and receiver={} ({})",
                exchange.getReferenceCode(), requester.getId(), receiver.getId(), itemSummary);
        return dtoMapper.toExchangeDto(exchange, requesterId, false);
    }

    @Transactional
    public ExchangeDto submitCounterOffer(Long exchangeId, Long actorId, ExchangeRequests.CounterOfferRequest req) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);

        if (!PENDING_STATUSES.contains(exchange.getStatus())) {
            throw new BadRequestException("Counteroffers are only allowed while the exchange is REQUESTED or NEGOTIATING.");
        }

        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        // Resolve offered & requested product lists (fallback to current exchange items if omitted)
        Set<Long> offeredIds = (req.getOfferedProductIds() != null && !req.getOfferedProductIds().isEmpty())
                ? sanitizeUniqueIds(req.getOfferedProductIds(), "offered")
                : exchange.getOfferedItems().stream().map(i -> i.getProduct().getId()).collect(Collectors.toCollection(LinkedHashSet::new));

        Set<Long> requestedIds = (req.getRequestedProductIds() != null && !req.getRequestedProductIds().isEmpty())
                ? sanitizeUniqueIds(req.getRequestedProductIds(), "requested")
                : exchange.getRequestedItems().stream().map(i -> i.getProduct().getId()).collect(Collectors.toCollection(LinkedHashSet::new));

        Set<Long> overlap = new HashSet<>(offeredIds);
        overlap.retainAll(requestedIds);
        if (!overlap.isEmpty()) {
            throw new BadRequestException("The same product cannot be on both sides of the exchange.");
        }

        Set<Long> allIds = new TreeSet<>();
        allIds.addAll(offeredIds);
        allIds.addAll(requestedIds);
        List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(allIds);
        if (lockedProducts.size() != allIds.size()) {
            throw new ResourceNotFoundException("One or more products in the counteroffer were not found.");
        }
        Map<Long, Product> productMap = lockedProducts.stream().collect(Collectors.toMap(Product::getId, p -> p));

        Long requesterId = exchange.getRequester().getId();
        Long receiverId = exchange.getReceiver().getId();

        List<Product> offeredProducts = offeredIds.stream().map(productMap::get).toList();
        List<Product> requestedProducts = requestedIds.stream().map(productMap::get).toList();

        for (Product p : offeredProducts) {
            if (!p.getOwner().getId().equals(requesterId)) {
                throw new BadRequestException("All offered items must belong to " + exchange.getRequester().getFullName() + ".");
            }
            if (p.getStatus() != ProductStatus.AVAILABLE) {
                throw new ConflictException("Product is no longer available: " + p.getName());
            }
        }
        for (Product p : requestedProducts) {
            if (!p.getOwner().getId().equals(receiverId)) {
                throw new BadRequestException("All requested items must belong to " + exchange.getReceiver().getFullName() + ".");
            }
            if (p.getStatus() != ProductStatus.AVAILABLE) {
                throw new ConflictException("Product is no longer available: " + p.getName());
            }
        }

        ensureNoActiveReservationConflict(allIds, exchangeId);

        // Supersede previous offers
        List<ExchangeOffer> existingOffers = offerRepository.findByExchangeRequestIdOrderByOfferNumberAsc(exchangeId);
        int nextNumber = 1;
        for (ExchangeOffer o : existingOffers) {
            o.setSuperseded(true);
            offerRepository.save(o);
            nextNumber = Math.max(nextNumber, o.getOfferNumber() + 1);
        }

        BigDecimal totalOffered = sumValues(offeredProducts);
        BigDecimal totalRequested = sumValues(requestedProducts);
        CashAdjustment cash = normalizeCash(req.getCashDirection(), req.getCashAmount());

        ExchangeOffer newOffer = saveOffer(exchange, actor, nextNumber, offeredProducts, requestedProducts,
                totalOffered, totalRequested, cash.direction(), cash.amount(), trimToNull(req.getMessage()));

        // Sync exchange current state with the latest offer
        exchange.getOfferedItems().clear();
        exchange.getRequestedItems().clear();
        exchangeRepository.flush();
        for (Product p : offeredProducts) {
            exchange.getOfferedItems().add(ExchangeRequestItem.builder()
                    .exchangeRequest(exchange).product(p).snapshotName(p.getName()).snapshotValue(p.getEstimatedValue()).build());
        }
        for (Product p : requestedProducts) {
            exchange.getRequestedItems().add(ExchangeRequestedItem.builder()
                    .exchangeRequest(exchange).product(p).snapshotName(p.getName()).snapshotValue(p.getEstimatedValue()).build());
        }
        exchange.setCashDirection(cash.direction());
        exchange.setCashAmount(cash.amount());
        exchange.setTotalOfferedValue(totalOffered);
        exchange.setTotalRequestedValue(totalRequested);
        exchange.setCurrentOfferId(newOffer.getId());
        exchange.setStatus(ExchangeStatus.NEGOTIATING);
        exchange = exchangeRepository.save(exchange);

        User otherParty = actorId.equals(requesterId) ? exchange.getReceiver() : exchange.getRequester();
        notificationService.create(
                otherParty,
                NotificationType.NEW_COUNTEROFFER,
                "New counteroffer on " + exchange.getReferenceCode(),
                actor.getFullName() + " sent counteroffer #" + nextNumber + ".",
                "/exchanges/" + exchange.getId()
        );

        boolean reviewed = reviewRepository.existsByExchangeRequestIdAndReviewerId(exchangeId, actorId);
        return dtoMapper.toExchangeDto(exchange, actorId, reviewed);
    }

    @Transactional
    public ExchangeDto acceptOffer(Long exchangeId, Long actorId) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);

        if (!PENDING_STATUSES.contains(exchange.getStatus())) {
            throw new BadRequestException("This exchange cannot be accepted in its current status: " + exchange.getStatus());
        }

        ExchangeOffer currentOffer = offerRepository.findTopByExchangeRequestIdOrderByOfferNumberDesc(exchangeId)
                .orElseThrow(() -> new BadRequestException("No active offer found to accept."));

        if (currentOffer.getProposer().getId().equals(actorId)) {
            throw new ForbiddenException("You cannot accept your own offer. Wait for the other party to respond.");
        }

        // Lock all involved products in deterministic ascending ID order
        Set<Long> productIds = new TreeSet<>();
        exchange.getOfferedItems().forEach(i -> productIds.add(i.getProduct().getId()));
        exchange.getRequestedItems().forEach(i -> productIds.add(i.getProduct().getId()));
        List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(productIds);

        for (Product p : lockedProducts) {
            if (p.getStatus() != ProductStatus.AVAILABLE) {
                throw new ConflictException("Product '" + p.getName() + "' is no longer available (" + p.getStatus() + ").");
            }
        }
        ensureNoActiveReservationConflict(productIds, exchangeId);

        // Reserve all agreed products!
        for (Product p : lockedProducts) {
            p.setStatus(ProductStatus.RESERVED);
            productRepository.save(p);
        }

        currentOffer.setAccepted(true);
        offerRepository.save(currentOffer);

        exchange.setStatus(ExchangeStatus.AGREED);
        exchange.setAgreedAt(Instant.now());
        exchange.setFinalAgreedTerms(buildFinalTermsSummary(exchange));
        exchange = exchangeRepository.save(exchange);

        // Cancel competing pending requests involving any of these reserved products
        cancelCompetingRequests(productIds, exchangeId, exchange.getReferenceCode());

        User otherParty = actorId.equals(exchange.getRequester().getId()) ? exchange.getReceiver() : exchange.getRequester();
        String actorName = actorId.equals(exchange.getRequester().getId()) ? exchange.getRequester().getFullName() : exchange.getReceiver().getFullName();
        notificationService.create(
                otherParty,
                NotificationType.EXCHANGE_AGREED,
                "Exchange agreed! (" + exchange.getReferenceCode() + ")",
                actorName + " accepted the offer. Products are now reserved—arrange a meeting to complete the swap.",
                "/exchanges/" + exchange.getId()
        );

        boolean reviewed = reviewRepository.existsByExchangeRequestIdAndReviewerId(exchangeId, actorId);
        return dtoMapper.toExchangeDto(exchange, actorId, reviewed);
    }

    @Transactional
    public ExchangeDto rejectExchange(Long exchangeId, Long actorId, String reason) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);

        if (!PENDING_STATUSES.contains(exchange.getStatus())) {
            throw new BadRequestException("Only pending exchange requests can be rejected.");
        }
        // Only the party receiving the current offer can reject it (requester uses cancel)
        ExchangeOffer currentOffer = offerRepository.findTopByExchangeRequestIdOrderByOfferNumberDesc(exchangeId).orElse(null);
        if (currentOffer != null && currentOffer.getProposer().getId().equals(actorId)) {
            throw new ForbiddenException("Use cancel to withdraw your own offer.");
        }

        exchange.setStatus(ExchangeStatus.REJECTED);
        exchange.setCancellationReason(trimToNull(reason));
        exchange = exchangeRepository.save(exchange);

        User otherParty = actorId.equals(exchange.getRequester().getId()) ? exchange.getReceiver() : exchange.getRequester();
        notificationService.create(
                otherParty,
                NotificationType.EXCHANGE_REJECTED,
                "Exchange declined (" + exchange.getReferenceCode() + ")",
                "Your exchange offer was declined." + (trimToNull(reason) != null ? " Reason: " + reason.trim() : ""),
                "/exchanges/" + exchange.getId()
        );

        return dtoMapper.toExchangeDto(exchange, actorId, false);
    }

    @Transactional
    public ExchangeDto cancelExchange(Long exchangeId, Long actorId, boolean isAdmin, String reason) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        if (!isAdmin) {
            requireParticipant(exchange, actorId);
        }
        if (exchange.getStatus().isTerminal()) {
            throw new BadRequestException("This exchange is already " + exchange.getStatus() + ".");
        }

        // Release reserved products back to AVAILABLE
        if (exchange.getStatus().isActiveReservation()) {
            Set<Long> productIds = new TreeSet<>();
            exchange.getOfferedItems().forEach(i -> productIds.add(i.getProduct().getId()));
            exchange.getRequestedItems().forEach(i -> productIds.add(i.getProduct().getId()));
            List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(productIds);
            for (Product p : lockedProducts) {
                if (p.getStatus() == ProductStatus.RESERVED) {
                    p.setStatus(ProductStatus.AVAILABLE);
                    productRepository.save(p);
                }
            }
        }

        exchange.setStatus(ExchangeStatus.CANCELLED);
        exchange.setCancelledAt(Instant.now());
        exchange.setCancellationReason(trimToNull(reason));
        exchange = exchangeRepository.save(exchange);

        if (!isAdmin) {
            User otherParty = actorId.equals(exchange.getRequester().getId()) ? exchange.getReceiver() : exchange.getRequester();
            notificationService.create(
                    otherParty,
                    NotificationType.EXCHANGE_CANCELLED,
                    "Exchange cancelled (" + exchange.getReferenceCode() + ")",
                    "The exchange was cancelled." + (trimToNull(reason) != null ? " Reason: " + reason.trim() : ""),
                    "/exchanges/" + exchange.getId()
            );
        } else {
            notificationService.create(exchange.getRequester(), NotificationType.EXCHANGE_CANCELLED,
                    "Exchange cancelled by admin (" + exchange.getReferenceCode() + ")",
                    "An administrator cancelled this exchange.", "/exchanges/" + exchange.getId());
            notificationService.create(exchange.getReceiver(), NotificationType.EXCHANGE_CANCELLED,
                    "Exchange cancelled by admin (" + exchange.getReferenceCode() + ")",
                    "An administrator cancelled this exchange.", "/exchanges/" + exchange.getId());
        }

        return dtoMapper.toExchangeDto(exchange, actorId, false);
    }

    @Transactional
    public ExchangeDto arrangeMeeting(Long exchangeId, Long actorId, ExchangeRequests.ArrangeMeetingRequest req) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);

        if (exchange.getStatus() != ExchangeStatus.AGREED && exchange.getStatus() != ExchangeStatus.MEETING_ARRANGED) {
            throw new BadRequestException("Meetings can only be arranged after both parties agree on the exchange.");
        }

        exchange.setMeetingLocationName(req.getMeetingLocationName().trim());
        exchange.setMeetingLatitude(req.getMeetingLatitude());
        exchange.setMeetingLongitude(req.getMeetingLongitude());
        exchange.setMeetingTime(req.getMeetingTime());
        exchange.setMeetingNotes(trimToNull(req.getMeetingNotes()));
        exchange.setStatus(ExchangeStatus.MEETING_ARRANGED);
        exchange = exchangeRepository.save(exchange);

        User otherParty = actorId.equals(exchange.getRequester().getId()) ? exchange.getReceiver() : exchange.getRequester();
        notificationService.create(
                otherParty,
                NotificationType.MEETING_ARRANGED,
                "Meeting arranged (" + exchange.getReferenceCode() + ")",
                "Meeting location set to " + exchange.getMeetingLocationName() + ".",
                "/exchanges/" + exchange.getId()
        );

        boolean reviewed = reviewRepository.existsByExchangeRequestIdAndReviewerId(exchangeId, actorId);
        return dtoMapper.toExchangeDto(exchange, actorId, reviewed);
    }

    @Transactional
    public ExchangeDto confirmCompletion(Long exchangeId, Long actorId) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);

        if (exchange.getStatus() != ExchangeStatus.AGREED && exchange.getStatus() != ExchangeStatus.MEETING_ARRANGED) {
            throw new BadRequestException("Only agreed or meeting-arranged exchanges can be confirmed as completed.");
        }

        boolean isRequester = actorId.equals(exchange.getRequester().getId());
        Instant now = Instant.now();
        if (isRequester) {
            if (exchange.isRequesterConfirmed()) {
                throw new BadRequestException("You have already confirmed completion.");
            }
            exchange.setRequesterConfirmed(true);
            exchange.setRequesterConfirmedAt(now);
        } else {
            if (exchange.isReceiverConfirmed()) {
                throw new BadRequestException("You have already confirmed completion.");
            }
            exchange.setReceiverConfirmed(true);
            exchange.setReceiverConfirmedAt(now);
        }

        // Complete ONLY after BOTH confirmations
        if (exchange.isRequesterConfirmed() && exchange.isReceiverConfirmed()) {
            Set<Long> productIds = new TreeSet<>();
            exchange.getOfferedItems().forEach(i -> productIds.add(i.getProduct().getId()));
            exchange.getRequestedItems().forEach(i -> productIds.add(i.getProduct().getId()));
            List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(productIds);
            for (Product p : lockedProducts) {
                p.setStatus(ProductStatus.EXCHANGED);
                productRepository.save(p);
            }

            User requester = exchange.getRequester();
            User receiver = exchange.getReceiver();
            requester.setCompletedExchangesCount((requester.getCompletedExchangesCount() == null ? 0 : requester.getCompletedExchangesCount()) + 1);
            receiver.setCompletedExchangesCount((receiver.getCompletedExchangesCount() == null ? 0 : receiver.getCompletedExchangesCount()) + 1);
            userRepository.save(requester);
            userRepository.save(receiver);

            exchange.setStatus(ExchangeStatus.COMPLETED);
            exchange.setCompletedAt(now);
            exchange = exchangeRepository.save(exchange);

            notificationService.create(requester, NotificationType.EXCHANGE_COMPLETED,
                    "Exchange completed! (" + exchange.getReferenceCode() + ")",
                    "Both parties confirmed! You can now leave a review for " + receiver.getFullName() + ".",
                    "/exchanges/" + exchange.getId());
            notificationService.create(receiver, NotificationType.EXCHANGE_COMPLETED,
                    "Exchange completed! (" + exchange.getReferenceCode() + ")",
                    "Both parties confirmed! You can now leave a review for " + requester.getFullName() + ".",
                    "/exchanges/" + exchange.getId());
        } else {
            exchange = exchangeRepository.save(exchange);
            User otherParty = isRequester ? exchange.getReceiver() : exchange.getRequester();
            String confirmerName = isRequester ? exchange.getRequester().getFullName() : exchange.getReceiver().getFullName();
            notificationService.create(otherParty, NotificationType.EXCHANGE_ACCEPTED,
                    "Completion confirmed (" + exchange.getReferenceCode() + ")",
                    confirmerName + " confirmed the exchange is complete. Please confirm to finalize.",
                    "/exchanges/" + exchange.getId());
        }

        boolean reviewed = reviewRepository.existsByExchangeRequestIdAndReviewerId(exchangeId, actorId);
        return dtoMapper.toExchangeDto(exchange, actorId, reviewed);
    }

    @Transactional
    public ExchangeDto raiseDispute(Long exchangeId, Long actorId, String reason) {
        ExchangeRequest exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        requireParticipant(exchange, actorId);
        if (exchange.getStatus() != ExchangeStatus.AGREED && exchange.getStatus() != ExchangeStatus.MEETING_ARRANGED) {
            throw new BadRequestException("Disputes can only be raised on agreed or meeting-arranged exchanges.");
        }
        exchange.setStatus(ExchangeStatus.DISPUTED);
        exchange.setDisputeReason(trimToNull(reason));
        exchange = exchangeRepository.save(exchange);

        User otherParty = actorId.equals(exchange.getRequester().getId()) ? exchange.getReceiver() : exchange.getRequester();
        notificationService.create(otherParty, NotificationType.EXCHANGE_DISPUTED,
                "Dispute raised (" + exchange.getReferenceCode() + ")",
                "A dispute was opened on this exchange and is pending review.",
                "/exchanges/" + exchange.getId());
        return dtoMapper.toExchangeDto(exchange, actorId, false);
    }

    @Transactional(readOnly = true)
    public ExchangeDto getExchangeById(Long exchangeId, Long viewerId, boolean isAdmin) {
        ExchangeRequest exchange = exchangeRepository.findById(exchangeId)
                .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found."));
        if (!isAdmin && !exchange.isParticipant(viewerId)) {
            throw new ForbiddenException("You are not authorized to view this exchange.");
        }
        boolean reviewed = viewerId != null && reviewRepository.existsByExchangeRequestIdAndReviewerId(exchangeId, viewerId);
        return dtoMapper.toExchangeDto(exchange, viewerId, reviewed);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExchangeDto> getMyExchanges(Long userId, ExchangeStatus status, int page, int size) {
        Page<ExchangeDto> result = exchangeRepository
                .findByParticipant(userId, status, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(e -> dtoMapper.toExchangeDto(e, userId,
                        reviewRepository.existsByExchangeRequestIdAndReviewerId(e.getId(), userId)));
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<ExchangeDto> getSentExchanges(Long userId) {
        return exchangeRepository.findSentByUser(userId).stream()
                .map(e -> dtoMapper.toExchangeDto(e, userId, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ExchangeDto> getReceivedExchanges(Long userId) {
        return exchangeRepository.findReceivedByUser(userId).stream()
                .map(e -> dtoMapper.toExchangeDto(e, userId, false))
                .toList();
    }

    private void ensureNoActiveReservationConflict(Collection<Long> productIds, Long excludeExchangeId) {
        List<ExchangeRequest> conflicts = exchangeRepository.findConflictingExchanges(
                productIds, ACTIVE_RESERVATION_STATUSES, excludeExchangeId);
        if (!conflicts.isEmpty()) {
            throw new ConflictException("One or more selected products are already reserved in another active exchange.");
        }
    }

    private void cancelCompetingRequests(Collection<Long> reservedProductIds, Long winningExchangeId, String winningCode) {
        List<ExchangeRequest> competing = exchangeRepository.findConflictingExchanges(
                reservedProductIds, PENDING_STATUSES, winningExchangeId);
        for (ExchangeRequest other : competing) {
            other.setStatus(ExchangeStatus.CANCELLED);
            other.setCancelledAt(Instant.now());
            other.setCancellationReason("One or more products were reserved in exchange " + winningCode);
            exchangeRepository.save(other);
            notificationService.create(other.getRequester(), NotificationType.EXCHANGE_CANCELLED,
                    "Request cancelled (" + other.getReferenceCode() + ")",
                    "A product in your request was reserved in another agreed exchange.",
                    "/exchanges/" + other.getId());
        }
    }

    private ExchangeOffer saveOffer(ExchangeRequest exchange, User proposer, int offerNumber,
                                    List<Product> offered, List<Product> requested,
                                    BigDecimal totalOffered, BigDecimal totalRequested,
                                    CashDirection cashDirection, BigDecimal cashAmount, String message) {
        ExchangeOffer offer = ExchangeOffer.builder()
                .exchangeRequest(exchange)
                .proposer(proposer)
                .offerNumber(offerNumber)
                .cashDirection(cashDirection)
                .cashAmount(cashAmount)
                .totalOfferedValue(totalOffered)
                .totalRequestedValue(totalRequested)
                .message(message)
                .accepted(false)
                .superseded(false)
                .build();
        for (Product p : offered) {
            offer.getItems().add(ExchangeOfferItem.builder()
                    .exchangeOffer(offer).product(p).side(OfferItemSide.OFFERED)
                    .snapshotName(p.getName()).snapshotValue(p.getEstimatedValue()).build());
        }
        for (Product p : requested) {
            offer.getItems().add(ExchangeOfferItem.builder()
                    .exchangeOffer(offer).product(p).side(OfferItemSide.REQUESTED)
                    .snapshotName(p.getName()).snapshotValue(p.getEstimatedValue()).build());
        }
        return offerRepository.save(offer);
    }

    private String buildFinalTermsSummary(ExchangeRequest exchange) {
        String offeredNames = exchange.getOfferedItems().stream()
                .map(i -> i.getSnapshotName() + " (" + DtoMapper.formatCurrency(i.getSnapshotValue()) + ")")
                .collect(Collectors.joining(", "));
        String requestedNames = exchange.getRequestedItems().stream()
                .map(i -> i.getSnapshotName() + " (" + DtoMapper.formatCurrency(i.getSnapshotValue()) + ")")
                .collect(Collectors.joining(", "));
        String cashText = DtoMapper.buildCashSummary(exchange.getCashDirection(), exchange.getCashAmount(),
                exchange.getRequester().getFullName(), exchange.getReceiver().getFullName(), null, exchange.getRequester().getId());
        return exchange.getRequester().getFullName() + " offers: [" + offeredNames + "] ↔ "
                + exchange.getReceiver().getFullName() + " offers: [" + requestedNames + "]. Cash: " + cashText
                + ". Note: Estimated values are user-provided approximations, not guaranteed market prices.";
    }

    private void requireParticipant(ExchangeRequest exchange, Long userId) {
        if (!exchange.isParticipant(userId)) {
            throw new ForbiddenException("Only participants of this exchange can perform this action.");
        }
    }

    private Set<Long> sanitizeUniqueIds(List<Long> rawIds, String side) {
        if (rawIds == null || rawIds.isEmpty()) {
            throw new BadRequestException("At least one " + side + " product must be selected.");
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : rawIds) {
            if (id != null) unique.add(id);
        }
        if (unique.isEmpty()) {
            throw new BadRequestException("At least one valid " + side + " product must be selected.");
        }
        return unique;
    }

    private BigDecimal sumValues(List<Product> products) {
        return products.stream()
                .map(Product::getEstimatedValue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private CashAdjustment normalizeCash(CashDirection direction, BigDecimal amount) {
        BigDecimal safeAmount = amount == null ? BigDecimal.ZERO : amount;
        if (safeAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Cash adjustment cannot be negative.");
        }
        if (direction == null || direction == CashDirection.NONE || safeAmount.compareTo(BigDecimal.ZERO) == 0) {
            return new CashAdjustment(CashDirection.NONE, BigDecimal.ZERO);
        }
        return new CashAdjustment(direction, safeAmount);
    }

    private String generateReferenceCode() {
        String chars = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return "SWK-" + chars;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    private record CashAdjustment(CashDirection direction, BigDecimal amount) {
    }
}
