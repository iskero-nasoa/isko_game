package com.gamearena.model;

import com.gamearena.model.enums.MatchStatus;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "matches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Match {

    @Id
    private String id;

    @DBRef
    private Tournament tournament;

    private Integer round;

    private LocalDateTime scheduledAt;

    @Builder.Default
    private MatchStatus status = MatchStatus.SCHEDULED;

    @DBRef
    private User playerA;

    @DBRef
    private User playerB;

    @Builder.Default
    private Integer scoreA = 0;

    @Builder.Default
    private Integer scoreB = 0;

    @DBRef
    private User winner;
}
