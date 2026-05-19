package com.gamearena.repository;

import com.gamearena.model.Match;
import com.gamearena.model.Tournament;
import com.gamearena.model.User;
import com.gamearena.model.enums.MatchStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchRepository extends MongoRepository<Match, String> {
    List<Match> findByTournament(Tournament tournament);
    List<Match> findByTournamentOrderByRoundAscIdAsc(Tournament tournament);
    List<Match> findByTournamentAndRound(Tournament tournament, Integer round);
    List<Match> findByPlayerAOrPlayerB(User playerA, User playerB);
    List<Match> findByStatus(MatchStatus status);
    long countByTournament(Tournament tournament);
    long countByTournamentAndStatus(Tournament tournament, MatchStatus status);
}
