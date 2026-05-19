package com.gamearena.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    // ── Public pages ──────────────────────────────────────────────────────────

    @Test
    void loginPage_isPublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());
    }

    @Test
    void registerPage_isPublic() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk());
    }

    // ── Registration ──────────────────────────────────────────────────────────

    @Test
    void register_validData_redirectsToLogin() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "integtest_user")
                        .param("email", "integtest@test.com")
                        .param("password", "password123")
                        .param("confirmPassword", "password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void register_passwordMismatch_redirectsToRegister() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "mismatchuser")
                        .param("email", "mismatch@test.com")
                        .param("password", "password123")
                        .param("confirmPassword", "different456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/register"));
    }

    @Test
    void register_duplicateUsername_redirectsToRegister() throws Exception {
        // "player1" is seeded by DataInitializer
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "player1")
                        .param("email", "unique999@test.com")
                        .param("password", "password123")
                        .param("confirmPassword", "password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/register"));
    }

    // ── Login ─────────────────────────────────────────────────────────────────

    @Test
    void login_validCredentials_authenticated() throws Exception {
        mockMvc.perform(formLogin("/login").user("player1").password("pass123"))
                .andExpect(authenticated().withUsername("player1"));
    }

    @Test
    void login_invalidCredentials_unauthenticated() throws Exception {
        mockMvc.perform(formLogin("/login").user("player1").password("wrongpass"))
                .andExpect(unauthenticated());
    }

    // ── Dashboard access control ──────────────────────────────────────────────

    @Test
    void dashboard_unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void dashboard_authenticated_returns200() throws Exception {
        mockMvc.perform(get("/dashboard")
                        .with(user("player1").roles("PLAYER")))
                .andExpect(status().isOk());
    }

    // ── Admin access control ──────────────────────────────────────────────────

    @Test
    void adminPanel_asPlayer_isForbidden() throws Exception {
        mockMvc.perform(get("/admin")
                        .with(user("player1").roles("PLAYER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPanel_asAdmin_returns200() throws Exception {
        mockMvc.perform(get("/admin")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }
}
