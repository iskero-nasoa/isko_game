package com.gamearena.service;

import com.gamearena.dto.GameStateDto;
import com.gamearena.model.GameSession;
import com.gamearena.model.Match;
import com.gamearena.model.User;
import com.gamearena.model.enums.GameSessionStatus;
import com.gamearena.model.enums.MatchStatus;
import com.gamearena.repository.GameSessionRepository;
import com.gamearena.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameSessionRepository gameSessionRepository;
    private final MatchRepository matchRepository;
    private final TournamentService tournamentService;
    private final UserService userService;

    private static final int[][] WIN_PATTERNS = {
        {0, 1, 2}, {3, 4, 5}, {6, 7, 8},  // rows
        {0, 3, 6}, {1, 4, 7}, {2, 5, 8},  // cols
        {0, 4, 8}, {2, 4, 6}               // diagonals
    };

    // ── Session management ────────────────────────────────────────────────────

    @Transactional
    public GameSession startGame(String matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found: " + matchId));

        // Idempotent: return existing session if one already exists
        return gameSessionRepository.findByMatch(match).orElseGet(() -> {
            if (match.getPlayerB() == null) {
                throw new IllegalStateException("Cannot start a bye match.");
            }
            match.setStatus(MatchStatus.IN_PROGRESS);
            matchRepository.save(match);

            return gameSessionRepository.save(GameSession.builder()
                    .match(match)
                    .boardState("---------")
                    .currentTurn(match.getPlayerA())
                    .status(GameSessionStatus.ACTIVE)
                    .build());
        });
    }

    @Transactional(readOnly = true)
    public GameSession getSessionById(String sessionId) {
        return gameSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Game session not found: " + sessionId));
    }

    @Transactional(readOnly = true)
    public GameStateDto getGameState(String sessionId) {
        return toDto(getSessionById(sessionId), null, null);
    }

    // ── Move processing ───────────────────────────────────────────────────────

    @Transactional
    public GameStateDto makeMove(String sessionId, String userId, int position) {
        GameSession session = getSessionById(sessionId);
        User user = userService.findById(userId);
        Match match = session.getMatch();

        if (session.getStatus() != GameSessionStatus.ACTIVE) {
            throw new IllegalStateException("Game is not active.");
        }
        if (!session.getCurrentTurn().getId().equals(userId)) {
            throw new IllegalStateException("It is not your turn.");
        }
        if (position < 0 || position > 8) {
            throw new IllegalArgumentException("Position must be 0–8.");
        }

        char[] board = session.getBoardState().toCharArray();
        if (board[position] != '-') {
            throw new IllegalStateException("That cell is already occupied.");
        }

        char symbol = match.getPlayerA().getId().equals(userId) ? 'X' : 'O';
        board[position] = symbol;
        session.setBoardState(new String(board));

        // Check for winner
        int[] winCells = findWinningCells(session.getBoardState());
        if (winCells != null) {
            session.setStatus(GameSessionStatus.FINISHED);
            gameSessionRepository.save(session);
            int scoreA = (symbol == 'X') ? 1 : 0;
            int scoreB = (symbol == 'O') ? 1 : 0;
            tournamentService.recordMatchResult(match.getId(), scoreA, scoreB);
            return toDto(session, user.getUsername() + " wins!", winCells);
        }

        // Check for draw
        if (session.getBoardState().indexOf('-') == -1) {
            session.setStatus(GameSessionStatus.FINISHED);
            gameSessionRepository.save(session);
            tournamentService.recordMatchResult(match.getId(), 0, 0);
            return toDto(session, "It's a draw!", null);
        }

        // Switch turn
        User next = match.getPlayerA().getId().equals(userId)
                ? match.getPlayerB()
                : match.getPlayerA();
        session.setCurrentTurn(next);
        gameSessionRepository.save(session);
        return toDto(session, null, null);
    }

    // ── Win detection ─────────────────────────────────────────────────────────

    private int[] findWinningCells(String board) {
        for (int[] p : WIN_PATTERNS) {
            char a = board.charAt(p[0]);
            if (a != '-' && a == board.charAt(p[1]) && a == board.charAt(p[2])) {
                return p;
            }
        }
        return null;
    }

    // ── DTO builder ───────────────────────────────────────────────────────────

    private GameStateDto toDto(GameSession session, String message, int[] winningCells) {
        Match match = session.getMatch();
        String winnerUsername = null;
        if (session.getStatus() == GameSessionStatus.FINISHED) {
            int[] wc = (winningCells != null) ? winningCells : findWinningCells(session.getBoardState());
            if (wc != null) {
                char winSymbol = session.getBoardState().charAt(wc[0]);
                winnerUsername = (winSymbol == 'X')
                        ? match.getPlayerA().getUsername()
                        : match.getPlayerB().getUsername();
            }
        }
        String currentTurnUsername = (session.getStatus() == GameSessionStatus.ACTIVE && session.getCurrentTurn() != null)
                ? session.getCurrentTurn().getUsername()
                : null;

        return GameStateDto.builder()
                .sessionId(session.getId())
                .board(session.getBoardState())
                .currentTurnUsername(currentTurnUsername)
                .playerAUsername(match.getPlayerA().getUsername())
                .playerBUsername(match.getPlayerB() != null ? match.getPlayerB().getUsername() : null)
                .status(session.getStatus().name())
                .winnerUsername(winnerUsername)
                .message(message)
                .winningCells(winningCells)
                .build();
    }
}
