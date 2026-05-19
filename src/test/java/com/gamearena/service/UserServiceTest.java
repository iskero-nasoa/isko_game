package com.gamearena.service;

import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
import com.gamearena.repository.PlayerStatsRepository;
import com.gamearena.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PlayerStatsRepository playerStatsRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User buildUser(String id, String username, String email, Role role) {
        return User.builder()
                .id(id).username(username).email(email)
                .password("encoded").role(role)
                .build();
    }

    @Test
    void register_Success() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@test.com")).thenReturn(false);
        when(passwordEncoder.encode("secret")).thenReturn("encoded");
        User saved = buildUser("1", "alice", "alice@test.com", Role.PLAYER);
        when(userRepository.save(any(User.class))).thenReturn(saved);
        when(playerStatsRepository.save(any(PlayerStats.class)))
                .thenReturn(PlayerStats.builder().user(saved).build());

        User result = userService.register("alice", "alice@test.com", "secret");

        assertThat(result.getUsername()).isEqualTo("alice");
        assertThat(result.getRole()).isEqualTo(Role.PLAYER);
        verify(passwordEncoder).encode("secret");
        verify(playerStatsRepository).save(any(PlayerStats.class));
    }

    @Test
    void register_DuplicateUsername() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.register("alice", "alice@test.com", "secret"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already taken");
    }

    @Test
    void register_DuplicateEmail() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register("alice", "alice@test.com", "secret"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void findByUsername_Found() {
        User user = buildUser("1", "alice", "alice@test.com", Role.PLAYER);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        User result = userService.findByUsername("alice");

        assertThat(result.getUsername()).isEqualTo("alice");
        assertThat(result.getId()).isEqualTo("1");
    }

    @Test
    void findByUsername_NotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.findByUsername("ghost"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User not found");
    }
}
