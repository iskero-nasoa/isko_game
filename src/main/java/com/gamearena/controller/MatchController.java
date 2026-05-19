package com.gamearena.controller;

import com.gamearena.model.Match;
import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
import com.gamearena.service.TournamentService;
import com.gamearena.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/matches")
@RequiredArgsConstructor
public class MatchController {

    private final TournamentService tournamentService;
    private final UserService userService;

    @GetMapping("/{id}")
    public String view(@PathVariable String id,
                       @AuthenticationPrincipal UserDetails principal,
                       Model model) {
        Match match = tournamentService.getMatchById(id);
        User currentUser = userService.findByUsername(principal.getUsername());
        boolean isOrganizer = match.getTournament().getOrganizer().getId().equals(currentUser.getId())
                || currentUser.getRole() == Role.ADMIN;

        model.addAttribute("match", match);
        model.addAttribute("isOrganizer", isOrganizer);
        model.addAttribute("currentUser", currentUser);
        return "matches/view";
    }

    @PostMapping("/{id}/result")
    public String submitResult(@PathVariable String id,
                               @RequestParam int scoreA,
                               @RequestParam int scoreB,
                               @AuthenticationPrincipal UserDetails principal,
                               RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(principal.getUsername());
            tournamentService.submitMatchResult(id, scoreA, scoreB, user.getId());
            redirectAttributes.addFlashAttribute("success", "Match result submitted.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/matches/" + id;
    }
}
