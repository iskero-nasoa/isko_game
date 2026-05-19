package com.gamearena.service;

import com.gamearena.dto.GameStateDto;
import com.gamearena.model.*;
import com.gamearena.model.enums.*;
import com.gamearena.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock GameSessionRepository gameSessionRepository;
    @Mock MatchRepository matchRepository;
    @Mock TournamentService tournamentService;
    @Mock UserService userService;

    @InjectMocks GameService gameService;

    private User user(String id, String username) {
        return User.builder()
                .id(id).username(username).email(username + "@test.com")
                .password("x").role(Role.PLAYER).build();
    }

    private Tournament tournament() {
        return Tournament.builder()
                .id("1").name("T").gameType("TicTac")
                .format(TournamentFormat.SINGLE_ELIMINATION)
                .status(TournamentStatus.IN_PROGRESS)
                .organizer(user("99", "org")).isInternal(true).build();
    }

    private Match match(User pA, User pB) {
        return Match.builder()
                .id("1").tournament(tournament()).round(1)
                .playerA(pA).playerB(pB).status(MatchStatus.SCHEDULED).build();
    }

    private GameSession session(Match m, String board, User currentTurn, GameSessionStatus status) {
        return GameSession.builder()
                .id("1").match(m).boardState(board)
                .currentTurn(currentTurn).status(status).build();
    }

    // ── startGame ─────────────────────────────────────────────────────────────

    @Test
    void startGame_Success() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);

        when(matchRepository.findById("1")).thenReturn(Optional.of(m));
        when(gameSessionRepository.findByMatch(m)).thenReturn(Optional.empty());
        when(matchRepository.save(any())).thenReturn(m);
        GameSession saved = session(m, "---------", pA, GameSessionStatus.ACTIVE);
        when(gameSessionRepository.save(any())).thenReturn(saved);

        GameSession result = gameService.startGame("1");

        assertThat(result.getBoardState()).isEqualTo("---------");
        assertThat(result.getStatus()).isEqualTo(GameSessionStatus.ACTIVE);
        assertThat(m.getStatus()).isEqualTo(MatchStatus.IN_PROGRESS);
    }

    @Test
    void startGame_IdempotentIfSessionExists() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        GameSession existing = session(m, "X--------", pA, GameSessionStatus.ACTIVE);

        when(matchRepository.findById("1")).thenReturn(Optional.of(m));
        when(gameSessionRepository.findByMatch(m)).thenReturn(Optional.of(existing));

        GameSession result = gameService.startGame("1");

        assertThat(result).isSameAs(existing);
        verify(gameSessionRepository, never()).save(any());
    }

    // ── makeMove ──────────────────────────────────────────────────────────────

    @Test
    void makeMove_Success() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        GameSession sess = session(m, "---------", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);
        when(gameSessionRepository.save(any())).thenReturn(sess);

        GameStateDto dto = gameService.makeMove("1", "1", 4);

        assertThat(dto.getBoard().charAt(4)).isEqualTo('X');
        assertThat(dto.getCurrentTurnUsername()).isEqualTo("bob");
        assertThat(dto.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void makeMove_WrongTurn() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        GameSession sess = session(m, "---------", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("2")).thenReturn(pB);

        assertThatThrownBy(() -> gameService.makeMove("1", "2", 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not your turn");
    }

    @Test
    void makeMove_OccupiedCell() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        // X placed at 0; it's pB's turn
        GameSession sess = session(m, "X--------", pB, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("2")).thenReturn(pB);

        assertThatThrownBy(() -> gameService.makeMove("1", "2", 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already occupied");
    }

    @Test
    void makeMove_GameNotActive() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        GameSession sess = session(m, "---------", pA, GameSessionStatus.FINISHED);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);

        assertThatThrownBy(() -> gameService.makeMove("1", "1", 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not active");
    }

    // ── win detection ─────────────────────────────────────────────────────────

    @Test
    void makeMove_WinDetection_Row() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        // pA plays position 2 → "XXX------" → row {0,1,2}
        GameSession sess = session(m, "XX-------", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);
        when(gameSessionRepository.save(any())).thenReturn(sess);
        doNothing().when(tournamentService).recordMatchResult(anyString(), anyInt(), anyInt());

        GameStateDto dto = gameService.makeMove("1", "1", 2);

        assertThat(dto.getStatus()).isEqualTo("FINISHED");
        assertThat(dto.getWinnerUsername()).isEqualTo("alice");
        assertThat(dto.getWinningCells()).containsExactly(0, 1, 2);
    }

    @Test
    void makeMove_WinDetection_Column() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        // pA plays position 6 → col {0,3,6}
        GameSession sess = session(m, "X--X-----", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);
        when(gameSessionRepository.save(any())).thenReturn(sess);
        doNothing().when(tournamentService).recordMatchResult(anyString(), anyInt(), anyInt());

        GameStateDto dto = gameService.makeMove("1", "1", 6);

        assertThat(dto.getStatus()).isEqualTo("FINISHED");
        assertThat(dto.getWinningCells()).containsExactly(0, 3, 6);
    }

    @Test
    void makeMove_WinDetection_Diagonal() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        // pA plays position 8 → diagonal {0,4,8}
        GameSession sess = session(m, "X---X----", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);
        when(gameSessionRepository.save(any())).thenReturn(sess);
        doNothing().when(tournamentService).recordMatchResult(anyString(), anyInt(), anyInt());

        GameStateDto dto = gameService.makeMove("1", "1", 8);

        assertThat(dto.getStatus()).isEqualTo("FINISHED");
        assertThat(dto.getWinningCells()).containsExactly(0, 4, 8);
    }

    // ── draw detection ────────────────────────────────────────────────────────

    @Test
    void makeMove_DrawDetection() {
        User pA = user("1", "alice");
        User pB = user("2", "bob");
        Match m = match(pA, pB);
        // Board: XOXXOOOX- (8 filled, '-' at index 8)
        // pA plays 8 → "XOXXOOOXX" — verified no win pattern, full board → draw
        GameSession sess = session(m, "XOXXOOOX-", pA, GameSessionStatus.ACTIVE);

        when(gameSessionRepository.findById("1")).thenReturn(Optional.of(sess));
        when(userService.findById("1")).thenReturn(pA);
        when(gameSessionRepository.save(any())).thenReturn(sess);
        doNothing().when(tournamentService).recordMatchResult(anyString(), anyInt(), anyInt());

        GameStateDto dto = gameService.makeMove("1", "1", 8);

        assertThat(dto.getStatus()).isEqualTo("FINISHED");
        assertThat(dto.getWinnerUsername()).isNull();
        assertThat(dto.getMessage()).containsIgnoringCase("draw");
        verify(tournamentService).recordMatchResult("1", 0, 0);
    }
}
