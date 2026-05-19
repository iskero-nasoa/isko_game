package com.gamearena.integration;

import com.gamearena.model.Match;
import com.gamearena.model.Tournament;
import com.gamearena.model.enums.TournamentStatus;
import com.gamearena.repository.MatchRepository;
import com.gamearena.repository.TournamentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TournamentIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired TournamentRepository tournamentRepository;
    @Autowired MatchRepository matchRepository;

    // ── List / create form access ─────────────────────────────────────────────

    @Test
    void tournamentList_authenticated_returns200() throws Exception {
        mockMvc.perform(get("/tournaments")
                        .with(user("player1").roles("PLAYER")))
                .andExpect(status().isOk());
    }

    @Test
    void createTournamentForm_asPlayer_isForbidden() throws Exception {
        mockMvc.perform(get("/tournaments/new")
                        .with(user("player1").roles("PLAYER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void createTournamentForm_asOrganizer_returns200() throws Exception {
        mockMvc.perform(get("/tournaments/new")
                        .with(user("organizer").roles("ORGANIZER")))
                .andExpect(status().isOk());
    }

    // ── Full tournament lifecycle flow ────────────────────────────────────────

    @Test
    void fullFlow_createOpenRegisterBracket() throws Exception {
        String uniqueName = "IT_Tournament_" + System.currentTimeMillis();

        // Step 1: organizer creates tournament
        mockMvc.perform(post("/tournaments")
                        .with(csrf())
                        .with(user("organizer").roles("ORGANIZER"))
                        .param("name", uniqueName)
                        .param("gameType", "Chess")
                        .param("format", "SINGLE_ELIMINATION"))
                .andExpect(status().is3xxRedirection());

        Tournament t = tournamentRepository.findAll().stream()
                .filter(x -> x.getName().equals(uniqueName))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Tournament not found in DB"));
        String id = t.getId();
        assertThat(t.getStatus()).isEqualTo(TournamentStatus.DRAFT);

        // Step 2: organizer opens registration
        mockMvc.perform(post("/tournaments/" + id + "/open-registration")
                        .with(csrf())
                        .with(user("organizer").roles("ORGANIZER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tournaments/" + id));

        assertThat(tournamentRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(TournamentStatus.REGISTRATION_OPEN);

        // Step 3: player1 and player2 register (both seeded by DataInitializer)
        mockMvc.perform(post("/tournaments/" + id + "/register")
                        .with(csrf())
                        .with(user("player1").roles("PLAYER")))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/tournaments/" + id + "/register")
                        .with(csrf())
                        .with(user("player2").roles("PLAYER")))
                .andExpect(status().is3xxRedirection());

        // Step 4: organizer generates bracket
        mockMvc.perform(post("/tournaments/" + id + "/generate-bracket")
                        .with(csrf())
                        .with(user("organizer").roles("ORGANIZER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tournaments/" + id));

        Tournament updated = tournamentRepository.findById(id).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(TournamentStatus.IN_PROGRESS);

        List<Match> matches = matchRepository.findByTournament(updated);
        assertThat(matches).hasSize(1); // 2 players → 1 match in SE
        assertThat(matches.get(0).getPlayerA()).isNotNull();
        assertThat(matches.get(0).getPlayerB()).isNotNull();
    }

    @Test
    void register_alreadyRegistered_redirectsWithoutDuplicate() throws Exception {
        String uniqueName = "IT_Dup_" + System.currentTimeMillis();

        // Create + open registration
        mockMvc.perform(post("/tournaments")
                        .with(csrf())
                        .with(user("organizer").roles("ORGANIZER"))
                        .param("name", uniqueName)
                        .param("gameType", "Chess")
                        .param("format", "SINGLE_ELIMINATION"))
                .andExpect(status().is3xxRedirection());

        Tournament t = tournamentRepository.findAll().stream()
                .filter(x -> x.getName().equals(uniqueName))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/tournaments/" + t.getId() + "/open-registration")
                        .with(csrf())
                        .with(user("organizer").roles("ORGANIZER")))
                .andExpect(status().is3xxRedirection());

        // Register player3 twice — second attempt should redirect (flash error) but not throw 500
        mockMvc.perform(post("/tournaments/" + t.getId() + "/register")
                        .with(csrf())
                        .with(user("player3").roles("PLAYER")))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/tournaments/" + t.getId() + "/register")
                        .with(csrf())
                        .with(user("player3").roles("PLAYER")))
                .andExpect(status().is3xxRedirection()); // still redirects, not 500
    }
}
