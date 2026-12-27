package com.swapkart.controller.web;

import com.swapkart.dto.auth.AuthResponse;
import com.swapkart.dto.auth.LoginRequest;
import com.swapkart.dto.auth.RegisterRequest;
import com.swapkart.exception.ApiException;
import com.swapkart.security.JwtService;
import com.swapkart.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthWebController {

    private final AuthService authService;
    private final JwtService jwtService;

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String next, Model model) {
        model.addAttribute("loginRequest", new LoginRequest());
        model.addAttribute("next", next);
        return "auth/login";
    }

    @PostMapping("/login")
    public String doLogin(@Valid @ModelAttribute LoginRequest loginRequest,
                          BindingResult result,
                          @RequestParam(required = false) String next,
                          HttpServletResponse response,
                          Model model) {
        if (result.hasErrors()) {
            model.addAttribute("next", next);
            return "auth/login";
        }
        try {
            AuthResponse auth = authService.login(loginRequest);
            jwtService.attachAuthCookie(response, auth.getAccessToken());
            if (next != null && next.startsWith("/") && !next.startsWith("//")) {
                return "redirect:" + next;
            }
            if (auth.getUser().getRole().name().equals("ADMIN")) {
                return "redirect:/admin";
            }
            return "redirect:/dashboard";
        } catch (ApiException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("next", next);
            return "auth/login";
        }
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("registerRequest", new RegisterRequest());
        return "auth/register";
    }

    @PostMapping("/register")
    public String doRegister(@Valid @ModelAttribute RegisterRequest registerRequest,
                             BindingResult result,
                             HttpServletResponse response,
                             RedirectAttributes redirectAttributes,
                             Model model) {
        if (result.hasErrors()) {
            return "auth/register";
        }
        try {
            AuthResponse auth = authService.register(registerRequest);
            jwtService.attachAuthCookie(response, auth.getAccessToken());
            redirectAttributes.addFlashAttribute("successMessage", "Welcome to SwapKart, " + auth.getUser().getFullName() + "!");
            return "redirect:/dashboard";
        } catch (ApiException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/register";
        }
    }
}
