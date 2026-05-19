package com.gamearena.repository;

import com.gamearena.model.GameSession;
import com.gamearena.model.Match;
import com.gamearena.model.enums.GameSessionStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GameSessionRepository extends MongoRepository<GameSession, String> {
    Optional<GameSession> findByMatch(Match match);
    List<GameSession> findByStatus(GameSessionStatus status);
}
