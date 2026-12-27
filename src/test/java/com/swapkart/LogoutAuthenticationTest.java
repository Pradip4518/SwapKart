package com.swapkart;

import com.swapkart.config.AppProperties;
import com.swapkart.entity.User;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.Role;
import com.swapkart.repository.UserRepository;
import com.swapkart.security.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LogoutAuthenticationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AppProperties appProperties;

    private String testEmail;
    private final String testPassword = "LogoutTest123";
    private final String testFullName = "Logout Tester";

    @BeforeEach
    void setUp() {
        testEmail = "logout-" + System.nanoTime() + "@swapkart.test";
        userRepository.save(User.builder()
                .fullName(testFullName)
                .email(testEmail)
                .passwordHash(passwordEncoder.encode(testPassword))
                .role(Role.USER)
                .accountStatus(AccountStatus.ACTIVE)
                .city("Bengaluru")
                .state("Karnataka")
                .build());
    }

    private Cookie loginViaWebForm(MockHttpSession session) throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session)
                        .with(csrf())
                        .param("email", testEmail)
                        .param("password", testPassword))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        List<String> setCookies = loginResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String jwtSetCookie = setCookies.stream()
                .filter(c -> c.startsWith("SWAP_TOKEN="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected SWAP_TOKEN Set-Cookie on login"));

        assertThat(jwtSetCookie)
                .contains("Path=/")
                .contains("HttpOnly")
                .contains("SameSite=Lax");

        String tokenValue = jwtSetCookie.substring("SWAP_TOKEN=".length(), jwtSetCookie.indexOf(';'));
        assertThat(tokenValue).isNotBlank();
        return new Cookie("SWAP_TOKEN", tokenValue);
    }

    @Test
    @DisplayName("Full web login -> logout -> expired cookie -> session invalidated -> homepage -> protected redirects -> refresh stays logged out")
    void testCompleteWebLogoutFlow() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Cookie authCookie = loginViaWebForm(session);

        // 1. Authenticated user sees profile on /dashboard and /
        MvcResult dashResult = mockMvc.perform(get("/dashboard")
                        .session(session)
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(dashResult.getResponse().getContentAsString()).contains(testFullName);
        assertThat(dashResult.getResponse().getHeader(HttpHeaders.CACHE_CONTROL))
                .contains("no-store")
                .contains("no-cache");

        MvcResult homeAuthResult = mockMvc.perform(get("/")
                        .session(session)
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(homeAuthResult.getResponse().getContentAsString())
                .contains(testFullName)
                .contains("/logout");

        // 2. POST /logout with valid CSRF token
        MvcResult logoutResult = mockMvc.perform(post("/logout")
                        .session(session)
                        .cookie(authCookie)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?loggedOut=true"))
                .andReturn();

        // Session invalidated & SecurityContext cleared
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        // SWAP_TOKEN cookie expired with matching attributes
        List<String> logoutCookies = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String expiredSwapCookie = logoutCookies.stream()
                .filter(c -> c.startsWith("SWAP_TOKEN="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected SWAP_TOKEN expiration Set-Cookie on logout"));
        assertThat(expiredSwapCookie)
                .startsWith("SWAP_TOKEN=;")
                .contains("Max-Age=0")
                .contains("Expires=Thu, 1 Jan 1970 00:00:00 GMT")
                .contains("Path=/")
                .contains("HttpOnly")
                .contains("SameSite=Lax");

        // JSESSIONID cookie expired as well
        assertThat(logoutCookies.stream().anyMatch(c -> c.startsWith("JSESSIONID=;") && c.contains("Max-Age=0"))).isTrue();

        // No-cache headers set on logout response
        assertThat(logoutResult.getResponse().getHeader(HttpHeaders.CACHE_CONTROL))
                .contains("no-store")
                .contains("no-cache");

        // 3. Homepage after logout shows logout toast and does NOT show user profile
        MvcResult homeAfterLogout = mockMvc.perform(get("/").param("loggedOut", "true"))
                .andExpect(status().isOk())
                .andReturn();
        String homeBody = homeAfterLogout.getResponse().getContentAsString();
        assertThat(homeBody)
                .contains("You have been logged out safely.")
                .contains("Log In")
                .contains("Join Free")
                .doesNotContain(testFullName);

        // Any session created for anonymous CSRF meta tag must NOT contain an authenticated SecurityContext
        if (homeAfterLogout.getRequest().getSession(false) != null) {
            assertThat(homeAfterLogout.getRequest().getSession(false).getAttribute("SPRING_SECURITY_CONTEXT")).isNull();
        }
        assertThat(homeAfterLogout.getRequest().getSession(false)).isNotSameAs(session);

        // 4. Protected pages redirect to /login after logout (without cookie)
        for (String protectedPath : List.of("/dashboard", "/profile", "/my-products", "/exchanges")) {
            mockMvc.perform(get(protectedPath))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("/login?next=*"));
        }

        // 5. Refreshing / and /products does NOT restore the authenticated profile
        MvcResult refreshedHome = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(refreshedHome.getResponse().getContentAsString())
                .contains("Log In")
                .doesNotContain(testFullName);

        MvcResult refreshedProducts = mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(refreshedProducts.getResponse().getContentAsString())
                .contains("Log In")
                .doesNotContain(testFullName);
    }

    @Test
    @DisplayName("POST /logout without CSRF token is rejected (CSRF protection preserved)")
    void testLogoutRequiresCsrfToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Cookie authCookie = loginViaWebForm(session);

        mockMvc.perform(post("/logout")
                        .session(session)
                        .cookie(authCookie))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/error?code=403"));

        // Session must NOT have been invalidated when CSRF failed
        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    @DisplayName("GET /logout does not log the user out (prevents CSRF force-logout)")
    void testGetLogoutDoesNotInvalidateSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Cookie authCookie = loginViaWebForm(session);

        mockMvc.perform(get("/logout")
                        .session(session)
                        .cookie(authCookie))
                .andExpect(result -> assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                        .noneMatch(c -> c.startsWith("SWAP_TOKEN=;") && c.contains("Max-Age=0")));

        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    @DisplayName("REST API /api/auth/logout clears cookie, session, and SecurityContext")
    void testApiLogoutClearsCookieAndSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Cookie authCookie = loginViaWebForm(session);

        MvcResult result = mockMvc.perform(post("/api/auth/logout")
                        .session(session)
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        String expiredSwapCookie = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("SWAP_TOKEN="))
                .findFirst()
                .orElseThrow();
        assertThat(expiredSwapCookie)
                .startsWith("SWAP_TOKEN=;")
                .contains("Max-Age=0")
                .contains("Path=/")
                .contains("HttpOnly")
                .contains("SameSite=Lax");
    }

    @Test
    @DisplayName("Cookie clearing uses matching Domain and Path attributes when configured")
    void testClearAuthCookieMatchesDomainAndPath() {
        String origDomain = appProperties.getJwt().getCookieDomain();
        String origPath = appProperties.getJwt().getCookiePath();
        boolean origSecure = appProperties.getJwt().isCookieSecure();
        try {
            appProperties.getJwt().setCookieDomain("swapkart.example.com");
            appProperties.getJwt().setCookiePath("/app");
            appProperties.getJwt().setCookieSecure(true);

            MockHttpServletResponse attachRes = new MockHttpServletResponse();
            jwtService.attachAuthCookie(attachRes, "sample-jwt");
            String attached = attachRes.getHeader(HttpHeaders.SET_COOKIE);
            assertThat(attached)
                    .contains("Domain=swapkart.example.com")
                    .contains("Path=/app")
                    .contains("Secure")
                    .contains("HttpOnly")
                    .contains("SameSite=Lax");

            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setContextPath("/app");
            MockHttpServletResponse clearRes = new MockHttpServletResponse();
            jwtService.clearAuthCookie(req, clearRes);
            String cleared = clearRes.getHeader(HttpHeaders.SET_COOKIE);
            assertThat(cleared)
                    .startsWith("SWAP_TOKEN=;")
                    .contains("Domain=swapkart.example.com")
                    .contains("Path=/app")
                    .contains("Max-Age=0")
                    .contains("Expires=Thu, 1 Jan 1970 00:00:00 GMT")
                    .contains("Secure")
                    .contains("HttpOnly")
                    .contains("SameSite=Lax");
        } finally {
            appProperties.getJwt().setCookieDomain(origDomain);
            appProperties.getJwt().setCookiePath(origPath);
            appProperties.getJwt().setCookieSecure(origSecure);
        }
    }
}
