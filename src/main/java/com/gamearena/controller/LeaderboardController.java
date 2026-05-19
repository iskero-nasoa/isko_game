package com.gamearena.controller;

import com.gamearena.repository.PlayerStatsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class LeaderboardController {

    private final PlayerStatsRepository playerStatsRepository;

    @GetMapping("/leaderboard")
    public String leaderboard(Model model) {
        model.addAttribute("entries", playerStatsRepository.findAllByOrderByRatingDesc());
        return "leaderboard";
    }
}
