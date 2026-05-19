package com.gamearena.service;

import com.gamearena.model.Match;
import com.gamearena.model.Participation;
import com.gamearena.model.PlayerStats;
import com.gamearena.model.Tournament;
import com.gamearena.model.User;
import com.gamearena.model.enums.MatchStatus;
import com.gamearena.model.enums.Role;
import com.gamearena.model.enums.TournamentFormat;
import com.gamearena.model.enums.TournamentStatus;
import com.gamearena.repository.MatchRepository;
import com.gamearena.repository.ParticipationRepository;
import com.gamearena.repository.PlayerStatsRepository;
import com.gamearena.repository.TournamentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TournamentService {

    private final TournamentRepository tournamentRepository;
    private final ParticipationRepository participationRepository;
    private final MatchRepository matchRepository;
    private final PlayerStatsRepository playerStatsRepository;
    private final UserService userService;

    // ── CRUD ──────────────────────────────────────────────────────────────────

    @Transactional
    public Tournament createTournament(String name, String gameType, TournamentFormat format,
                                       LocalDateTime startDate, Integer maxParticipants,
                                       boolean isInternal, String organizerId) {
        User organizer = userService.findById(organizerId);
        return tournamentRepository.save(Tournament.builder()
                .name(name)
                .gameType(gameType)
                .format(format)
                .startDate(startDate)
                .maxParticipants(maxParticipants)
                .isInternal(isInternal)
                .organizer(organizer)
                .status(TournamentStatus.DRAFT)
                .build());
    }

    @Transactional(readOnly = true)
    public List<Tournament> getAllTournaments() {
        return tournamentRepository.findAll(Sort.by(Sort.Direction.DESC, "startDate"));
    }

    @Transactional(readOnly = true)
    public List<Tournament> getTournamentsByStatus(TournamentStatus status) {
        return tournamentRepository.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public Tournament getTournamentById(String id) {
        return tournamentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Tournament not found: " + id));
    }

    // ── Registration ──────────────────────────────────────────────────────────

    @Transactional
    public void registerForTournament(String tournamentId, String userId) {
        Tournament tournament = getTournamentById(tournamentId);
        User user = userService.findById(userId);

        if (tournament.getStatus() != TournamentStatus.REGISTRATION_OPEN) {
            throw new IllegalStateException("Tournament is not open for registration.");
        }
        if (participationRepository.existsByTournamentAndUser(tournament, user)) {
            throw new IllegalStateException("You are already registered for this tournament.");
        }
        if (tournament.getMaxParticipants() != null) {
            long current = participationRepository.countByTournament(tournament);
            if (current >= tournament.getMaxParticipants()) {
                throw new IllegalStateException("Tournament has reached its maximum number of participants.");
            }
        }

        participationRepository.save(Participation.builder()
                .tournament(tournament)
                .user(user)
                .build());
    }

    @Transactional(readOnly = true)
    public List<Participation> getParticipants(String tournamentId) {
        return participationRepository.findByTournament(getTournamentById(tournamentId));
    }

    @Transactional(readOnly = true)
    public boolean isRegistered(String tournamentId, String userId) {
        Tournament tournament = getTournamentById(tournamentId);
        User user = userService.findById(userId);
        return participationRepository.existsByTournamentAndUser(tournament, user);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Transactional
    public void openRegistration(String tournamentId, String requesterId) {
        Tournament tournament = getTournamentById(tournamentId);
        assertOrganizer(tournament, requesterId);
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT tournaments can be opened for registration.");
        }
        tournament.setStatus(TournamentStatus.REGISTRATION_OPEN);
        tournamentRepository.save(tournament);
    }

    @Transactional
    public void cancelTournament(String tournamentId, String requesterId) {
        Tournament tournament = getTournamentById(tournamentId);
        assertOrganizer(tournament, requesterId);
        if (tournament.getStatus() == TournamentStatus.COMPLETED) {
            throw new IllegalStateException("Completed tournaments cannot be cancelled.");
        }
        tournament.setStatus(TournamentStatus.CANCELLED);
        tournamentRepository.save(tournament);
    }

    // ── Bracket generation ────────────────────────────────────────────────────

    @Transactional
    public void generateBracket(String tournamentId, String requesterId) {
        Tournament tournament = getTournamentById(tournamentId);
        assertOrganizer(tournament, requesterId);
        if (tournament.getStatus() != TournamentStatus.REGISTRATION_OPEN) {
            throw new IllegalStateException("Bracket can only be generated when registration is open.");
        }

        List<Participation> participations = participationRepository.findByTournament(tournament);
        if (participations.size() < 2) {
            throw new IllegalStateException("At least 2 participants are required to generate a bracket.");
        }

        List<User> players = participations.stream()
                .map(Participation::getUser)
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(players);

        if (tournament.getFormat() == TournamentFormat.ROUND_ROBIN) {
            generateRoundRobinMatches(tournament, players);
        } else {
            generateSingleEliminationRound(tournament, players, 1);
        }

        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        tournamentRepository.save(tournament);
    }

    private void generateSingleEliminationRound(Tournament tournament, List<User> players, int round) {
        for (int i = 0; i + 1 < players.size(); i += 2) {
            matchRepository.save(Match.builder()
                    .tournament(tournament)
                    .round(round)
                    .playerA(players.get(i))
                    .playerB(players.get(i + 1))
                    .build());
        }
        if (players.size() % 2 != 0) {
            User byePlayer = players.get(players.size() - 1);
            matchRepository.save(Match.builder()
                    .tournament(tournament)
                    .round(round)
                    .playerA(byePlayer)
                    .playerB(null)
                    .status(MatchStatus.COMPLETED)
                    .winner(byePlayer)
                    .build());
        }
    }

    private void generateRoundRobinMatches(Tournament tournament, List<User> players) {
        for (int i = 0; i < players.size(); i++) {
            for (int j = i + 1; j < players.size(); j++) {
                matchRepository.save(Match.builder()
                        .tournament(tournament)
                        .round(1)
                        .playerA(players.get(i))
                        .playerB(players.get(j))
                        .build());
            }
        }
    }

    // ── Match result ──────────────────────────────────────────────────────────

    /**
     * Organizer-gated result submission (from web form).
     */
    @Transactional
    public void submitMatchResult(String matchId, int scoreA, int scoreB, String requesterId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found: " + matchId));
        assertOrganizer(match.getTournament(), requesterId);
        applyMatchResult(match, scoreA, scoreB);
    }

    /**
     * Trusted internal call from GameService after a Tic-Tac-Toe game finishes.
     * No organizer check — the game logic itself is the authority.
     */
    @Transactional
    public void recordMatchResult(String matchId, int scoreA, int scoreB) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found: " + matchId));
        if (match.getStatus() == MatchStatus.COMPLETED) return; // idempotent
        applyMatchResult(match, scoreA, scoreB);
    }

    private void applyMatchResult(Match match, int scoreA, int scoreB) {
        if (match.getStatus() == MatchStatus.COMPLETED) {
            throw new IllegalStateException("Match result has already been submitted.");
        }
        match.setScoreA(scoreA);
        match.setScoreB(scoreB);
        match.setStatus(MatchStatus.COMPLETED);

        User winner = null;
        if (scoreA > scoreB) {
            winner = match.getPlayerA();
            applyRatingChange(match.getPlayerA(), match.getPlayerB(), 1);
        } else if (scoreB > scoreA) {
            winner = match.getPlayerB();
            applyRatingChange(match.getPlayerA(), match.getPlayerB(), -1);
        } else {
            applyRatingChange(match.getPlayerA(), match.getPlayerB(), 0);
        }
        match.setWinner(winner);
        matchRepository.save(match);

        Tournament tournament = match.getTournament();
        if (tournament.getFormat() == TournamentFormat.ROUND_ROBIN) {
            checkRoundRobinComplete(tournament);
        } else {
            advanceSingleElimination(tournament, match.getRound());
        }
    }

    private void applyRatingChange(User playerA, User playerB, int result) {
        if (playerB == null) return; // bye match — no rating change
        PlayerStats statsA = playerStatsRepository.findByUser(playerA)
                .orElse(PlayerStats.builder().user(playerA).build());
        PlayerStats statsB = playerStatsRepository.findByUser(playerB)
                .orElse(PlayerStats.builder().user(playerB).build());

        if (result > 0) {
            statsA.setWins(statsA.getWins() + 1);
            statsA.setRating(statsA.getRating() + 25);
            statsB.setLosses(statsB.getLosses() + 1);
            statsB.setRating(Math.max(0, statsB.getRating() - 25));
        } else if (result < 0) {
            statsB.setWins(statsB.getWins() + 1);
            statsB.setRating(statsB.getRating() + 25);
            statsA.setLosses(statsA.getLosses() + 1);
            statsA.setRating(Math.max(0, statsA.getRating() - 25));
        } else {
            statsA.setDraws(statsA.getDraws() + 1);
            statsB.setDraws(statsB.getDraws() + 1);
        }

        playerStatsRepository.save(statsA);
        playerStatsRepository.save(statsB);
    }

    private void advanceSingleElimination(Tournament tournament, int round) {
        List<Match> roundMatches = matchRepository.findByTournamentAndRound(tournament, round);
        boolean allDone = roundMatches.stream().allMatch(m -> m.getStatus() == MatchStatus.COMPLETED);
        if (!allDone) return;

        List<User> winners = roundMatches.stream()
                .filter(m -> m.getWinner() != null)
                .map(Match::getWinner)
                .collect(Collectors.toList());

        if (winners.size() <= 1) {
            tournament.setStatus(TournamentStatus.COMPLETED);
            tournamentRepository.save(tournament);
            return;
        }
        generateSingleEliminationRound(tournament, winners, round + 1);
    }

    private void checkRoundRobinComplete(Tournament tournament) {
        long total = matchRepository.countByTournament(tournament);
        long completed = matchRepository.countByTournamentAndStatus(tournament, MatchStatus.COMPLETED);
        if (total > 0 && total == completed) {
            tournament.setStatus(TournamentStatus.COMPLETED);
            tournamentRepository.save(tournament);
        }
    }

    // ── Match queries (used by controllers) ───────────────────────────────────

    @Transactional(readOnly = true)
    public List<Match> getMatchesForTournament(String tournamentId) {
        return matchRepository.findByTournamentOrderByRoundAscIdAsc(getTournamentById(tournamentId));
    }

    @Transactional(readOnly = true)
    public Match getMatchById(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found: " + matchId));
    }

    // ── Authorization helper ──────────────────────────────────────────────────

    private void assertOrganizer(Tournament tournament, String requesterId) {
        User requester = userService.findById(requesterId);
        boolean isOrganizer = tournament.getOrganizer().getId().equals(requesterId);
        boolean isAdmin = requester.getRole() == Role.ADMIN;
        if (!isOrganizer && !isAdmin) {
            throw new IllegalStateException("Only the tournament organizer or an admin can perform this action.");
        }
    }
}
