package com.gamearena.controller;

import com.gamearena.model.User;
import com.gamearena.model.enums.Role;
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

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final TournamentService tournamentService;

    @GetMapping({"", "/panel"})
    public String panel(Model model) {
        model.addAttribute("users", userService.findAll());
        model.addAttribute("tournaments", tournamentService.getAllTournaments());
        return "admin/panel";
    }

    @GetMapping("/users")
    public String listUsers(Model model) {
        model.addAttribute("users", userService.findAll());
        return "admin/users";
    }

    @PostMapping("/promote/{userId}")
    public String promote(@PathVariable String userId,
                          @RequestParam(defaultValue = "ORGANIZER") String role,
                          RedirectAttributes redirectAttributes) {
        try {
            Role targetRole = Role.valueOf(role.toUpperCase());
            userService.promoteToRole(userId, targetRole);
            redirectAttributes.addFlashAttribute("success",
                    "User promoted to " + targetRole.name() + ".");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", "Invalid role: " + role);
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/panel";
    }

    @PostMapping("/cancel-tournament/{id}")
    public String cancelTournament(@PathVariable String id,
                                   @AuthenticationPrincipal UserDetails principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            User admin = userService.findByUsername(principal.getUsername());
            tournamentService.cancelTournament(id, admin.getId());
            redirectAttributes.addFlashAttribute("success", "Tournament cancelled.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/panel";
    }
}
