package com.gamearena.service;

import com.gamearena.model.*;
import com.gamearena.model.enums.*;
import com.gamearena.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TournamentServiceTest {

    @Mock TournamentRepository tournamentRepository;
    @Mock ParticipationRepository participationRepository;
    @Mock MatchRepository matchRepository;
    @Mock PlayerStatsRepository playerStatsRepository;
    @Mock UserService userService;

    @InjectMocks TournamentService tournamentService;

    private User user(String id, String username, Role role) {
        return User.builder()
                .id(id).username(username).email(username + "@test.com")
                .password("x").role(role).build();
    }

    private Tournament tournament(String id, TournamentStatus status, User organizer, TournamentFormat format) {
        return Tournament.builder()
                .id(id).name("Test").gameType("Chess").format(format)
                .status(status).organizer(organizer)
                .maxParticipants(8).isInternal(false).build();
    }

    private PlayerStats emptyStats(User u) {
        return PlayerStats.builder().user(u).build();
    }

    // ── createTournament ──────────────────────────────────────────────────────

    @Test
    void createTournament_Success() {
        User org = user("1", "org", Role.ORGANIZER);
        Tournament saved = tournament("1", TournamentStatus.DRAFT, org, TournamentFormat.SINGLE_ELIMINATION);
        when(userService.findById("1")).thenReturn(org);
        when(tournamentRepository.save(any())).thenReturn(saved);

        Tournament result = tournamentService.createTournament(
                "Test", "Chess", TournamentFormat.SINGLE_ELIMINATION,
                LocalDateTime.now(), 8, false, "1");

        assertThat(result.getStatus()).isEqualTo(TournamentStatus.DRAFT);
        verify(tournamentRepository).save(any(Tournament.class));
    }

    // ── openRegistration ──────────────────────────────────────────────────────

    @Test
    void openRegistration_Success() {
        User org = user("1", "org", Role.ORGANIZER);
        Tournament t = tournament("1", TournamentStatus.DRAFT, org, TournamentFormat.SINGLE_ELIMINATION);
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("1")).thenReturn(org);
        when(tournamentRepository.save(any())).thenReturn(t);

        tournamentService.openRegistration("1", "1");

        assertThat(t.getStatus()).isEqualTo(TournamentStatus.REGISTRATION_OPEN);
    }

    @Test
    void openRegistration_WrongStatus() {
        User org = user("1", "org", Role.ORGANIZER);
        Tournament t = tournament("1", TournamentStatus.IN_PROGRESS, org, TournamentFormat.SINGLE_ELIMINATION);
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("1")).thenReturn(org);

        assertThatThrownBy(() -> tournamentService.openRegistration("1", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DRAFT");
    }

    // ── registerForTournament ─────────────────────────────────────────────────

    @Test
    void registerForTournament_Success() {
        User org = user("1", "org", Role.ORGANIZER);
        User player = user("2", "p1", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.REGISTRATION_OPEN, org, TournamentFormat.SINGLE_ELIMINATION);
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("2")).thenReturn(player);
        when(participationRepository.existsByTournamentAndUser(t, player)).thenReturn(false);
        when(participationRepository.countByTournament(t)).thenReturn(0L);

        tournamentService.registerForTournament("1", "2");

        verify(participationRepository).save(any(Participation.class));
    }

    @Test
    void registerForTournament_AlreadyRegistered() {
        User org = user("1", "org", Role.ORGANIZER);
        User player = user("2", "p1", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.REGISTRATION_OPEN, org, TournamentFormat.SINGLE_ELIMINATION);
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("2")).thenReturn(player);
        when(participationRepository.existsByTournamentAndUser(t, player)).thenReturn(true);

        assertThatThrownBy(() -> tournamentService.registerForTournament("1", "2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void registerForTournament_TournamentFull() {
        User org = user("1", "org", Role.ORGANIZER);
        User player = user("2", "p1", Role.PLAYER);
        Tournament t = Tournament.builder()
                .id("1").name("T").gameType("Chess")
                .format(TournamentFormat.SINGLE_ELIMINATION)
                .status(TournamentStatus.REGISTRATION_OPEN)
                .organizer(org).maxParticipants(2).isInternal(false).build();
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("2")).thenReturn(player);
        when(participationRepository.existsByTournamentAndUser(t, player)).thenReturn(false);
        when(participationRepository.countByTournament(t)).thenReturn(2L);

        assertThatThrownBy(() -> tournamentService.registerForTournament("1", "2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("maximum");
    }

    @Test
    void registerForTournament_WrongStatus() {
        User org = user("1", "org", Role.ORGANIZER);
        User player = user("2", "p1", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.DRAFT, org, TournamentFormat.SINGLE_ELIMINATION);
        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("2")).thenReturn(player);

        assertThatThrownBy(() -> tournamentService.registerForTournament("1", "2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not open for registration");
    }

    // ── generateBracket ───────────────────────────────────────────────────────

    @Test
    void generateBracket_SingleElimination() {
        User org = user("1", "org", Role.ORGANIZER);
        Tournament t = tournament("1", TournamentStatus.REGISTRATION_OPEN, org, TournamentFormat.SINGLE_ELIMINATION);
        List<User> players = List.of(
                user("2", "p1", Role.PLAYER), user("3", "p2", Role.PLAYER),
                user("4", "p3", Role.PLAYER), user("5", "p4", Role.PLAYER));
        List<Participation> parts = players.stream()
                .map(p -> Participation.builder().tournament(t).user(p).build())
                .toList();

        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("1")).thenReturn(org);
        when(participationRepository.findByTournament(t)).thenReturn(parts);
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tournamentRepository.save(any())).thenReturn(t);

        tournamentService.generateBracket("1", "1");

        // 4 players → 2 matches
        verify(matchRepository, times(2)).save(any(Match.class));
        assertThat(t.getStatus()).isEqualTo(TournamentStatus.IN_PROGRESS);
    }

    @Test
    void generateBracket_RoundRobin() {
        User org = user("1", "org", Role.ORGANIZER);
        Tournament t = tournament("1", TournamentStatus.REGISTRATION_OPEN, org, TournamentFormat.ROUND_ROBIN);
        List<User> players = List.of(
                user("2", "p1", Role.PLAYER), user("3", "p2", Role.PLAYER),
                user("4", "p3", Role.PLAYER), user("5", "p4", Role.PLAYER));
        List<Participation> parts = players.stream()
                .map(p -> Participation.builder().tournament(t).user(p).build())
                .toList();

        when(tournamentRepository.findById("1")).thenReturn(Optional.of(t));
        when(userService.findById("1")).thenReturn(org);
        when(participationRepository.findByTournament(t)).thenReturn(parts);
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tournamentRepository.save(any())).thenReturn(t);

        tournamentService.generateBracket("1", "1");

        // 4*(4-1)/2 = 6 matches
        verify(matchRepository, times(6)).save(any(Match.class));
    }

    // ── submitMatchResult ─────────────────────────────────────────────────────

    @Test
    void submitMatchResult_Success() {
        User org = user("1", "org", Role.ORGANIZER);
        User pA = user("2", "pA", Role.PLAYER);
        User pB = user("3", "pB", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.IN_PROGRESS, org, TournamentFormat.ROUND_ROBIN);
        Match match = Match.builder().id("10").tournament(t).round(1)
                .playerA(pA).playerB(pB).status(MatchStatus.SCHEDULED).build();

        when(matchRepository.findById("10")).thenReturn(Optional.of(match));
        when(userService.findById("1")).thenReturn(org);
        when(playerStatsRepository.findByUser(pA)).thenReturn(Optional.of(emptyStats(pA)));
        when(playerStatsRepository.findByUser(pB)).thenReturn(Optional.of(emptyStats(pB)));
        when(matchRepository.save(any())).thenReturn(match);
        when(matchRepository.countByTournament(t)).thenReturn(1L);
        when(matchRepository.countByTournamentAndStatus(t, MatchStatus.COMPLETED)).thenReturn(1L);
        when(tournamentRepository.save(any())).thenReturn(t);

        tournamentService.submitMatchResult("10", 3, 1, "1");

        assertThat(match.getStatus()).isEqualTo(MatchStatus.COMPLETED);
        assertThat(match.getWinner()).isEqualTo(pA);
        assertThat(match.getScoreA()).isEqualTo(3);
        assertThat(match.getScoreB()).isEqualTo(1);
    }

    @Test
    void submitMatchResult_AdvancesWinner() {
        User org = user("1", "org", Role.ORGANIZER);
        User pA = user("2", "pA", Role.PLAYER);
        User pB = user("3", "pB", Role.PLAYER);
        User pC = user("4", "pC", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.IN_PROGRESS, org, TournamentFormat.SINGLE_ELIMINATION);

        // match1: pA vs pB (to be decided), match2: already COMPLETED, winner pC
        Match match1 = Match.builder().id("10").tournament(t).round(1)
                .playerA(pA).playerB(pB).status(MatchStatus.SCHEDULED).build();
        Match match2 = Match.builder().id("11").tournament(t).round(1)
                .playerA(pC).playerB(pB).status(MatchStatus.COMPLETED).winner(pC).build();

        when(matchRepository.findById("10")).thenReturn(Optional.of(match1));
        when(userService.findById("1")).thenReturn(org);
        when(playerStatsRepository.findByUser(pA)).thenReturn(Optional.of(emptyStats(pA)));
        when(playerStatsRepository.findByUser(pB)).thenReturn(Optional.of(emptyStats(pB)));
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        // After match1 is set COMPLETED in memory, findByTournamentAndRound returns both as done
        when(matchRepository.findByTournamentAndRound(t, 1)).thenReturn(List.of(match1, match2));

        tournamentService.submitMatchResult("10", 1, 0, "1");

        // Expect: match1 result saved + new round 2 match saved (pA vs pC)
        ArgumentCaptor<Match> captor = ArgumentCaptor.forClass(Match.class);
        verify(matchRepository, atLeast(2)).save(captor.capture());
        boolean hasRound2 = captor.getAllValues().stream()
                .anyMatch(m -> m.getRound() != null && m.getRound() == 2);
        assertThat(hasRound2).isTrue();
    }

    @Test
    void submitMatchResult_CompletesTournament() {
        User org = user("1", "org", Role.ORGANIZER);
        User pA = user("2", "pA", Role.PLAYER);
        User pB = user("3", "pB", Role.PLAYER);
        Tournament t = tournament("1", TournamentStatus.IN_PROGRESS, org, TournamentFormat.SINGLE_ELIMINATION);

        Match match = Match.builder().id("10").tournament(t).round(1)
                .playerA(pA).playerB(pB).status(MatchStatus.SCHEDULED).build();

        when(matchRepository.findById("10")).thenReturn(Optional.of(match));
        when(userService.findById("1")).thenReturn(org);
        when(playerStatsRepository.findByUser(pA)).thenReturn(Optional.of(emptyStats(pA)));
        when(playerStatsRepository.findByUser(pB)).thenReturn(Optional.of(emptyStats(pB)));
        when(matchRepository.save(any())).thenReturn(match);
        // Only 1 match → 1 winner → tournament complete
        when(matchRepository.findByTournamentAndRound(t, 1)).thenReturn(List.of(match));
        when(tournamentRepository.save(any())).thenReturn(t);

        tournamentService.submitMatchResult("10", 1, 0, "1");

        assertThat(t.getStatus()).isEqualTo(TournamentStatus.COMPLETED);
        verify(tournamentRepository).save(t);
    }
}
