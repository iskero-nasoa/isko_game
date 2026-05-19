package com.gamearena.controller;

import com.gamearena.model.Match;
import com.gamearena.model.Participation;
import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import com.gamearena.model.enums.MatchStatus;
import com.gamearena.model.enums.TournamentStatus;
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

import java.util.List;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final UserService userService;
    private final MatchRepository matchRepository;
    private final ParticipationRepository participationRepository;
    private final PlayerStatsRepository playerStatsRepository;

    @GetMapping({"/", "/dashboard"})
    public String dashboard(@AuthenticationPrincipal UserDetails principal, Model model) {
        User user = userService.findByUsername(principal.getUsername());

        // Upcoming matches (SCHEDULED or IN_PROGRESS) where the user is a player
        List<Match> upcomingMatches = matchRepository
                .findByPlayerAOrPlayerB(user, user)
                .stream()
                .filter(m -> m.getStatus() == MatchStatus.SCHEDULED
                          || m.getStatus() == MatchStatus.IN_PROGRESS)
                .toList();

        // Tournaments the user has registered for that are still active
        List<Participation> myTournaments = participationRepository.findByUser(user)
                .stream()
                .filter(p -> p.getTournament().getStatus() == TournamentStatus.REGISTRATION_OPEN
                          || p.getTournament().getStatus() == TournamentStatus.IN_PROGRESS)
                .toList();

        PlayerStats stats = playerStatsRepository.findByUser(user)
                .orElse(PlayerStats.builder().user(user).build());
        int total = stats.getWins() + stats.getLosses() + stats.getDraws();
        int winRate = total > 0 ? (int) Math.round(stats.getWins() * 100.0 / total) : 0;

        model.addAttribute("user", user);
        model.addAttribute("upcomingMatches", upcomingMatches);
        model.addAttribute("myTournaments", myTournaments);
        model.addAttribute("stats", stats);
        model.addAttribute("winRate", winRate);
        return "dashboard";
    }
}
