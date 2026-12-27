package com.swapkart.service;

import com.swapkart.dto.auth.AuthResponse;
import com.swapkart.dto.auth.LoginRequest;
import com.swapkart.dto.auth.RegisterRequest;
import com.swapkart.entity.User;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.Role;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ConflictException;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.UserRepository;
import com.swapkart.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DtoMapper dtoMapper;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }
        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .phoneNumber(trimToNull(request.getPhoneNumber()))
                .locationName(trimToNull(request.getLocationName()))
                .city(trimToNull(request.getCity()))
                .state(trimToNull(request.getState()))
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .role(Role.USER)
                .accountStatus(AccountStatus.ACTIVE)
                .lastLoginAt(Instant.now())
                .build();
        user = userRepository.save(user);
        String token = jwtService.generateToken(user);
        log.info("Registered new SwapKart user id={} email={}", user.getId(), user.getEmail());
        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getExpirationMs())
                .user(dtoMapper.toUserProfile(user))
                .build();
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new BadRequestException("Invalid email or password."));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Invalid email or password.");
        }
        if (user.getAccountStatus() == AccountStatus.SUSPENDED) {
            throw new ForbiddenException("Your account has been suspended. Please contact support.");
        }
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);
        String token = jwtService.generateToken(user);
        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getExpirationMs())
                .user(dtoMapper.toUserProfile(user))
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
