package com.gamearena.controller;

import com.gamearena.model.Match;
import com.gamearena.model.Participation;
import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import com.gamearena.model.enums.MatchStatus;
import com.gamearena.repository.MatchRepository;
import com.gamearena.repository.ParticipationRepository;
import com.gamearena.repository.PlayerStatsRepository;
import com.gamearena.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Comparator;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class ProfileController {

    private final UserService userService;
    private final PlayerStatsRepository playerStatsRepository;
    private final MatchRepository matchRepository;
    private final ParticipationRepository participationRepository;

    @GetMapping("/profile")
    public String ownProfile(@AuthenticationPrincipal UserDetails principal) {
        User user = userService.findByUsername(principal.getUsername());
        return "redirect:/users/" + user.getId();
    }

    @GetMapping("/users/{id}")
    public String profile(@PathVariable String id, Model model) {
        User profileUser = userService.findById(id);
        PlayerStats stats = playerStatsRepository.findByUser(profileUser)
                .orElse(PlayerStats.builder().user(profileUser).build());

        List<Match> recentMatches = matchRepository.findByPlayerAOrPlayerB(profileUser, profileUser)
                .stream()
                .filter(m -> m.getStatus() == MatchStatus.COMPLETED)
                .sorted(Comparator.comparing(Match::getId).reversed())
                .limit(10)
                .toList();

        List<Participation> participations = participationRepository.findByUser(profileUser);

        int total = stats.getWins() + stats.getLosses() + stats.getDraws();
        int winRate = total > 0 ? (int) Math.round(stats.getWins() * 100.0 / total) : 0;

        model.addAttribute("profileUser", profileUser);
        model.addAttribute("stats", stats);
        model.addAttribute("recentMatches", recentMatches);
        model.addAttribute("participations", participations);
        model.addAttribute("winRate", winRate);
        return "users/profile";
    }
}
