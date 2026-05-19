package com.gamearena.model;

import com.gamearena.model.enums.TournamentFormat;
import com.gamearena.model.enums.TournamentStatus;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "tournaments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tournament {

    @Id
    private String id;

    private String name;

    private String gameType;

    private TournamentFormat format;

    @Builder.Default
    private TournamentStatus status = TournamentStatus.DRAFT;

    private LocalDateTime startDate;

    private Integer maxParticipants;

    @Builder.Default
    private Boolean isInternal = false;

    @DBRef
    private User organizer;
}
