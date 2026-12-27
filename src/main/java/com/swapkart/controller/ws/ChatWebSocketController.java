package com.swapkart.controller.ws;

import com.swapkart.dto.message.MessageDtos;
import com.swapkart.security.CustomUserDetails;
import com.swapkart.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatWebSocketController {

    private final MessageService messageService;

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload MessageDtos.SendMessageRequest request, Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            messageService.sendMessage(user.getId(), request);
        } else {
            log.warn("Rejected unauthenticated STOMP message attempt.");
        }
    }
}
