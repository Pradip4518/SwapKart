package com.swapkart.controller.web;

import com.swapkart.security.CustomUserDetails;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.MapsService;
import com.swapkart.service.MessageService;
import com.swapkart.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "com.swapkart.controller.web")
@RequiredArgsConstructor
public class GlobalModelAttributes {

    private final NotificationService notificationService;
    private final MessageService messageService;
    private final MapsService mapsService;

    @ModelAttribute
    public void populateCommonAttributes(Model model) {
        CustomUserDetails user = SecurityUtils.getCurrentUser().orElse(null);
        model.addAttribute("currentUser", user);
        model.addAttribute("isAuthenticated", user != null);
        model.addAttribute("isAdmin", user != null && user.getRole().name().equals("ADMIN"));
        model.addAttribute("googleMapsConfigured", mapsService.isGoogleMapsConfigured());
        if (user != null) {
            model.addAttribute("navUnreadNotifications", notificationService.getUnreadCount(user.getId()));
            model.addAttribute("navUnreadMessages", messageService.getUnreadCount(user.getId()));
        } else {
            model.addAttribute("navUnreadNotifications", 0L);
            model.addAttribute("navUnreadMessages", 0L);
        }
    }
}
