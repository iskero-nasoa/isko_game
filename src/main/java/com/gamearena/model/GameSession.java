package com.gamearena.model;

import com.gamearena.model.enums.GameSessionStatus;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "game_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GameSession {

    @Id
    private String id;

    @DBRef
    private Match match;

    // 9 dashes represent an empty 3x3 Tic-Tac-Toe board (index 0-8)
    @Builder.Default
    private String boardState = "---------";

    @DBRef
    private User currentTurn;

    @Builder.Default
    private GameSessionStatus status = GameSessionStatus.WAITING;

    @CreatedDate
    private LocalDateTime createdAt;
}
