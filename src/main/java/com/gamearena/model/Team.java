package com.gamearena.model;

import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Document(collection = "teams")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Team {

    @Id
    private String id;

    @Indexed(unique = true)
    private String name;

    @DBRef
    private User captain;

    @DBRef
    @Builder.Default
    private Set<User> members = new HashSet<>();

    @CreatedDate
    private LocalDateTime createdAt;
}
