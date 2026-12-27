package com.swapkart.controller.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class CustomErrorController implements ErrorController {

    @RequestMapping("/error")
    public String handleError(HttpServletRequest request,
                              @RequestParam(required = false) Integer code,
                              Model model) {
        Object statusAttr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int statusCode = code != null ? code : (statusAttr != null ? Integer.parseInt(statusAttr.toString()) : 500);
        String title = switch (statusCode) {
            case 403 -> "Access Denied";
            case 404 -> "Page Not Found";
            case 401 -> "Authentication Required";
            default -> "Something Went Wrong";
        };
        String message = switch (statusCode) {
            case 403 -> "You don't have permission to access this page.";
            case 404 -> "The page or product you're looking for doesn't exist or was moved.";
            case 401 -> "Please sign in to continue.";
            default -> "An unexpected error occurred. Please try again shortly.";
        };
        model.addAttribute("statusCode", statusCode);
        model.addAttribute("errorTitle", title);
        model.addAttribute("errorMessage", message);
        return "pages/error";
    }
}
