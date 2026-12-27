package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.message.MessageDtos;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.MessageService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
@Tag(name = "Messages")
public class MessageRestController {

    private final MessageService messageService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<MessageDtos.ConversationSummaryDto>>> getConversations() {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(messageService.getConversations(userId)));
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<List<MessageDtos.MessageDto>>> getConversation(@PathVariable String conversationId) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(messageService.getConversationMessages(conversationId, userId)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MessageDtos.MessageDto>> sendMessage(
            @Valid @RequestBody MessageDtos.SendMessageRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message sent.", messageService.sendMessage(userId, request)));
    }
}
