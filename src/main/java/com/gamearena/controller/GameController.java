package com.gamearena.controller;

import com.gamearena.dto.GameStateDto;
import com.gamearena.model.GameSession;
import com.gamearena.model.Match;
import com.gamearena.model.User;
import com.gamearena.service.GameService;
import com.gamearena.service.TournamentService;
import com.gamearena.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final TournamentService tournamentService;
    private final UserService userService;

    /**
     * Show the Tic-Tac-Toe board for a match.
     * Validates the user is playerA or playerB and the tournament is internal.
     */
    @GetMapping("/matches/{matchId}/play")
    public String play(@PathVariable String matchId,
                       @AuthenticationPrincipal UserDetails principal,
                       Model model,
                       RedirectAttributes redirectAttributes) {
        Match match = tournamentService.getMatchById(matchId);
        User currentUser = userService.findByUsername(principal.getUsername());

        if (!Boolean.TRUE.equals(match.getTournament().getIsInternal())) {
            redirectAttributes.addFlashAttribute("error", "This match is not part of an internal tournament.");
            return "redirect:/matches/" + matchId;
        }
        if (match.getPlayerB() == null) {
            redirectAttributes.addFlashAttribute("error", "Cannot play a bye match.");
            return "redirect:/matches/" + matchId;
        }

        boolean isPlayerA = match.getPlayerA().getId().equals(currentUser.getId());
        boolean isPlayerB = match.getPlayerB().getId().equals(currentUser.getId());
        if (!isPlayerA && !isPlayerB) {
            redirectAttributes.addFlashAttribute("error", "You are not a player in this match.");
            return "redirect:/matches/" + matchId;
        }

        GameSession session = gameService.startGame(matchId);

        model.addAttribute("sessionId", session.getId());
        model.addAttribute("matchId", matchId);
        model.addAttribute("tournamentId", match.getTournament().getId());
        model.addAttribute("playerAUsername", match.getPlayerA().getUsername());
        model.addAttribute("playerBUsername", match.getPlayerB().getUsername());
        model.addAttribute("currentUsername", currentUser.getUsername());
        return "game/play";
    }

    /**
     * REST endpoint returning the current game state as JSON.
     * Used by the page on load to populate the initial board.
     */
    @GetMapping("/api/game/{sessionId}/state")
    @ResponseBody
    public ResponseEntity<GameStateDto> getState(@PathVariable String sessionId) {
        return ResponseEntity.ok(gameService.getGameState(sessionId));
    }
}
