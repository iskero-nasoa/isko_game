package com.gamearena.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GameStateDto {
    private String sessionId;
    private String board;               // 9-char string: '-', 'X', 'O'
    private String currentTurnUsername; // null when game is over
    private String playerAUsername;     // always plays X
    private String playerBUsername;     // always plays O
    private String status;              // WAITING | ACTIVE | FINISHED
    private String winnerUsername;      // null = draw or game ongoing
    private String message;             // end-of-game summary
    private int[] winningCells;         // 3 indices or null
}
