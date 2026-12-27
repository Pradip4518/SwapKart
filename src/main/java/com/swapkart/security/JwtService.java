package com.swapkart.security;

import com.swapkart.config.AppProperties;
import com.swapkart.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
@RequiredArgsConstructor
@Slf4j
public class JwtService {

    private final AppProperties appProperties;
    private SecretKey signingKey;

    @PostConstruct
    void init() {
        String rawSecret = appProperties.getJwt().getSecret();
        if (rawSecret == null || rawSecret.isBlank()) {
            byte[] randomBytes = new byte[48];
            new SecureRandom().nextBytes(randomBytes);
            this.signingKey = Keys.hmacShaKeyFor(randomBytes);
            log.warn("JWT_SECRET environment variable is not set. Generated an ephemeral runtime key; set JWT_SECRET for persistent tokens across restarts.");
            return;
        }
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(rawSecret.trim());
        } catch (IllegalArgumentException ex) {
            keyBytes = rawSecret.trim().getBytes(StandardCharsets.UTF_8);
        }
        if (keyBytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
            keyBytes = padded;
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(appProperties.getJwt().getExpirationMs());
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .claim("name", user.getFullName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            return claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getExpirationMs() {
        return appProperties.getJwt().getExpirationMs();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String resolveTokenFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            String cookieName = appProperties.getJwt().getCookieName();
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }

    public String getCookieName() {
        return appProperties.getJwt().getCookieName();
    }

    public String getCookiePath() {
        String path = appProperties.getJwt().getCookiePath();
        return (path == null || path.isBlank()) ? "/" : path.trim();
    }

    public void attachAuthCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = buildCookie(getCookieName(), token, Duration.ofMillis(appProperties.getJwt().getExpirationMs()),
                getCookiePath(), true);
        response.addHeader("Set-Cookie", cookie.toString());
    }

    public void clearAuthCookie(HttpServletResponse response) {
        clearAuthCookie(null, response);
    }

    public void clearAuthCookie(HttpServletRequest request, HttpServletResponse response) {
        String configuredPath = getCookiePath();
        ResponseCookie cookie = buildCookie(getCookieName(), "", Duration.ZERO, configuredPath, true);
        response.addHeader("Set-Cookie", cookie.toString());

        // Also clear under context path if a non-root context path differs from configuredPath
        if (request != null) {
            String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isBlank() && !contextPath.equals(configuredPath)) {
                ResponseCookie ctxCookie = buildCookie(getCookieName(), "", Duration.ZERO, contextPath, true);
                response.addHeader("Set-Cookie", ctxCookie.toString());
            }
        }
    }

    public void clearSessionCookie(HttpServletRequest request, HttpServletResponse response) {
        String path = (request != null && request.getContextPath() != null && !request.getContextPath().isBlank())
                ? request.getContextPath()
                : "/";
        ResponseCookie sessionCookie = ResponseCookie.from("JSESSIONID", "")
                .httpOnly(true)
                .secure(appProperties.getJwt().isCookieSecure())
                .path(path)
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader("Set-Cookie", sessionCookie.toString());
        if (!"/".equals(path)) {
            ResponseCookie rootSessionCookie = ResponseCookie.from("JSESSIONID", "")
                    .httpOnly(true)
                    .secure(appProperties.getJwt().isCookieSecure())
                    .path("/")
                    .maxAge(Duration.ZERO)
                    .build();
            response.addHeader("Set-Cookie", rootSessionCookie.toString());
        }
    }

    private ResponseCookie buildCookie(String name, String value, Duration maxAge, String path, boolean httpOnly) {
        AppProperties.Jwt jwt = appProperties.getJwt();
        String sameSite = (jwt.getCookieSameSite() == null || jwt.getCookieSameSite().isBlank())
                ? "Lax" : jwt.getCookieSameSite().trim();
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value)
                .httpOnly(httpOnly)
                .secure(jwt.isCookieSecure())
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge);
        String domain = jwt.getCookieDomain();
        if (domain != null && !domain.isBlank()) {
            builder.domain(domain.trim());
        }
        return builder.build();
    }
}
