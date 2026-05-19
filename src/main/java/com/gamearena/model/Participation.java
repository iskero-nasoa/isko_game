package com.gamearena.model;

import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "participations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Participation {

    @Id
    private String id;

    @DBRef
    private Tournament tournament;

    @DBRef
    private User user;

    @DBRef
    private Team team;

    @CreatedDate
    private LocalDateTime registeredAt;
}
