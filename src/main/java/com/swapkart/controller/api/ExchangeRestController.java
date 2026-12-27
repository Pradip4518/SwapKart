package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.PageResponse;
import com.swapkart.dto.exchange.ExchangeDto;
import com.swapkart.dto.exchange.ExchangeRequests;
import com.swapkart.enums.ExchangeStatus;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.ExchangeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/exchanges")
@RequiredArgsConstructor
@Tag(name = "Exchanges")
public class ExchangeRestController {

    private final ExchangeService exchangeService;

    @PostMapping
    public ResponseEntity<ApiResponse<ExchangeDto>> createExchange(
            @Valid @RequestBody ExchangeRequests.CreateExchangeRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ExchangeDto dto = exchangeService.createExchange(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Exchange request sent successfully.", dto));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<PageResponse<ExchangeDto>>> myExchanges(
            @RequestParam(required = false) ExchangeStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(exchangeService.getMyExchanges(userId, status, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ExchangeDto>> getExchange(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(exchangeService.getExchangeById(id, userId, SecurityUtils.isAdmin())));
    }

    @PostMapping("/{id}/offers")
    public ResponseEntity<ApiResponse<ExchangeDto>> counterOffer(
            @PathVariable Long id,
            @Valid @RequestBody ExchangeRequests.CounterOfferRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Counteroffer sent.", exchangeService.submitCounterOffer(id, userId, request)));
    }

    @PutMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<ExchangeDto>> accept(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Offer accepted! Products are now reserved.",
                exchangeService.acceptOffer(id, userId)));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<ExchangeDto>> reject(
            @PathVariable Long id,
            @RequestBody(required = false) ExchangeRequests.ReasonRequest body) {
        Long userId = SecurityUtils.requireCurrentUserId();
        String reason = body != null ? body.getReason() : null;
        return ResponseEntity.ok(ApiResponse.ok("Exchange request declined.",
                exchangeService.rejectExchange(id, userId, reason)));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ExchangeDto>> cancel(
            @PathVariable Long id,
            @RequestBody(required = false) ExchangeRequests.ReasonRequest body) {
        Long userId = SecurityUtils.requireCurrentUserId();
        String reason = body != null ? body.getReason() : null;
        return ResponseEntity.ok(ApiResponse.ok("Exchange cancelled.",
                exchangeService.cancelExchange(id, userId, SecurityUtils.isAdmin(), reason)));
    }

    @PutMapping("/{id}/meeting")
    public ResponseEntity<ApiResponse<ExchangeDto>> arrangeMeeting(
            @PathVariable Long id,
            @Valid @RequestBody ExchangeRequests.ArrangeMeetingRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Meeting details updated.",
                exchangeService.arrangeMeeting(id, userId, request)));
    }

    @PutMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<ExchangeDto>> confirmCompletion(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ExchangeDto dto = exchangeService.confirmCompletion(id, userId);
        String msg = dto.getStatus() == ExchangeStatus.COMPLETED
                ? "Exchange completed! You can now leave a review."
                : "Your confirmation was recorded. Waiting for the other participant.";
        return ResponseEntity.ok(ApiResponse.ok(msg, dto));
    }

    @PutMapping("/{id}/dispute")
    public ResponseEntity<ApiResponse<ExchangeDto>> raiseDispute(
            @PathVariable Long id,
            @RequestBody(required = false) ExchangeRequests.ReasonRequest body) {
        Long userId = SecurityUtils.requireCurrentUserId();
        String reason = body != null ? body.getReason() : null;
        return ResponseEntity.ok(ApiResponse.ok("Dispute submitted for review.",
                exchangeService.raiseDispute(id, userId, reason)));
    }
}
