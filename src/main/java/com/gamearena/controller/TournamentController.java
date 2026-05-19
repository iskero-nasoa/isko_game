package com.gamearena.controller;

import com.gamearena.model.Match;
import com.gamearena.model.Participation;
import com.gamearena.model.Tournament;
import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
import com.gamearena.model.enums.TournamentFormat;
import com.gamearena.model.enums.TournamentStatus;
import com.gamearena.service.TournamentService;
import com.gamearena.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/tournaments")
@RequiredArgsConstructor
public class TournamentController {

    private final TournamentService tournamentService;
    private final UserService userService;

    // ── List ──────────────────────────────────────────────────────────────

    @GetMapping
    public String list(@RequestParam(required = false) String status, Model model) {
        List<Tournament> tournaments;
        if (status != null && !status.isBlank()) {
            try {
                TournamentStatus ts = TournamentStatus.valueOf(status.toUpperCase());
                tournaments = tournamentService.getTournamentsByStatus(ts);
                model.addAttribute("selectedStatus", ts);
            } catch (IllegalArgumentException e) {
                tournaments = tournamentService.getAllTournaments();
            }
        } else {
            tournaments = tournamentService.getAllTournaments();
        }
        model.addAttribute("tournaments", tournaments);
        model.addAttribute("statuses", TournamentStatus.values());
        return "tournaments/list";
    }

    // ── Create form ───────────────────────────────────────────────────────

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public String createForm(Model model) {
        model.addAttribute("formats", TournamentFormat.values());
        return "tournaments/create";
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public String create(
            @RequestParam String name,
            @RequestParam String gameType,
            @RequestParam TournamentFormat format,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) Integer maxParticipants,
            @RequestParam(defaultValue = "false") boolean isInternal,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes redirectAttributes) {

        try {
            User organizer = userService.findByUsername(principal.getUsername());
            LocalDateTime start = (startDate != null && !startDate.isBlank())
                    ? LocalDateTime.parse(startDate)
                    : null;
            Tournament t = tournamentService.createTournament(
                    name, gameType, format, start, maxParticipants, isInternal, organizer.getId());
            redirectAttributes.addFlashAttribute("success", "Tournament \"" + t.getName() + "\" created.");
            return "redirect:/tournaments/" + t.getId();
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/tournaments/new";
        }
    }

    // ── Detail ────────────────────────────────────────────────────────────

    @GetMapping("/{id}")
    public String view(@PathVariable String id,
                       @AuthenticationPrincipal UserDetails principal,
                       Model model) {
        Tournament tournament = tournamentService.getTournamentById(id);
        List<Participation> participants = tournamentService.getParticipants(id);
        User currentUser = userService.findByUsername(principal.getUsername());

        boolean isOrganizer = tournament.getOrganizer().getId().equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        boolean isRegistered = tournamentService.isRegistered(id, currentUser.getId());

        List<Match> matches = tournamentService.getMatchesForTournament(id);
        Map<Integer, List<Match>> matchesByRound = new LinkedHashMap<>();
        for (Match m : matches) {
            matchesByRound.computeIfAbsent(m.getRound(), k -> new ArrayList<>()).add(m);
        }

        model.addAttribute("tournament", tournament);
        model.addAttribute("participants", participants);
        model.addAttribute("participantCount", participants.size());
        model.addAttribute("isOrganizer", isOrganizer || isAdmin);
        model.addAttribute("isRegistered", isRegistered);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("matchesByRound", matchesByRound);
        return "tournaments/view";
    }

    // ── Generate bracket ──────────────────────────────────────────────────────

    @PostMapping("/{id}/generate-bracket")
    public String generateBracket(@PathVariable String id,
                                  @AuthenticationPrincipal UserDetails principal,
                                  RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(principal.getUsername());
            tournamentService.generateBracket(id, user.getId());
            redirectAttributes.addFlashAttribute("success", "Bracket generated! Tournament is now in progress.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tournaments/" + id;
    }

    // ── Register ──────────────────────────────────────────────────────────

    @PostMapping("/{id}/register")
    public String register(@PathVariable String id,
                           @AuthenticationPrincipal UserDetails principal,
                           RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(principal.getUsername());
            tournamentService.registerForTournament(id, user.getId());
            redirectAttributes.addFlashAttribute("success", "You have been registered for the tournament!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tournaments/" + id;
    }

    // ── Open registration ─────────────────────────────────────────────────

    @PostMapping("/{id}/open-registration")
    public String openRegistration(@PathVariable String id,
                                   @AuthenticationPrincipal UserDetails principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(principal.getUsername());
            tournamentService.openRegistration(id, user.getId());
            redirectAttributes.addFlashAttribute("success", "Registration is now open!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tournaments/" + id;
    }

    // ── Cancel ────────────────────────────────────────────────────────────

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable String id,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(principal.getUsername());
            tournamentService.cancelTournament(id, user.getId());
            redirectAttributes.addFlashAttribute("success", "Tournament has been cancelled.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tournaments/" + id;
    }
}
