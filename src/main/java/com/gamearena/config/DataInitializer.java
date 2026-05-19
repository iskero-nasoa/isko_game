package com.gamearena.config;

import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
import com.gamearena.repository.PlayerStatsRepository;
import com.gamearena.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PlayerStatsRepository playerStatsRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createIfAbsent("admin",      "admin@gamearena.local",     "admin123",  Role.ADMIN);
        createIfAbsent("organizer",  "organizer@gamearena.local", "org123",    Role.ORGANIZER);
        createIfAbsent("player1",    "player1@gamearena.local",   "pass123",   Role.PLAYER);
        createIfAbsent("player2",    "player2@gamearena.local",   "pass123",   Role.PLAYER);
        createIfAbsent("player3",    "player3@gamearena.local",   "pass123",   Role.PLAYER);
        createIfAbsent("player4",    "player4@gamearena.local",   "pass123",   Role.PLAYER);
    }

    private void createIfAbsent(String username, String email, String password, Role role) {
        if (userRepository.existsByUsername(username)) return;
        User user = userRepository.save(User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .build());
        playerStatsRepository.save(PlayerStats.builder().user(user).build());
        log.info("Seeded {} account: {}", role, username);
    }
}
