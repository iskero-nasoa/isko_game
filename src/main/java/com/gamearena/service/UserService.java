package com.gamearena.service;

import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
import com.gamearena.repository.PlayerStatsRepository;
import com.gamearena.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PlayerStatsRepository playerStatsRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User register(String username, String email, String password) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email '" + email + "' is already registered.");
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(Role.PLAYER)
                .build();

        user = userRepository.save(user);

        PlayerStats stats = PlayerStats.builder()
                .user(user)
                .build();
        playerStatsRepository.save(stats);

        return user;
    }

    @Transactional(readOnly = true)
    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username));
    }

    @Transactional(readOnly = true)
    public UserProfileView getUserProfile(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        PlayerStats stats = playerStatsRepository.findByUser(user)
                .orElseGet(() -> PlayerStats.builder().user(user).build());
        return new UserProfileView(user, stats);
    }

    @Transactional(readOnly = true)
    public User findById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
    }

    @Transactional
    public void promoteToOrganizer(String userId) {
        promoteToRole(userId, Role.ORGANIZER);
    }

    @Transactional
    public void promoteToRole(String userId, Role targetRole) {
        User user = findById(userId);
        user.setRole(targetRole);
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public java.util.List<User> findAll() {
        return userRepository.findAllByOrderByUsernameAsc();
    }

    public record UserProfileView(User user, PlayerStats stats) {}
}
