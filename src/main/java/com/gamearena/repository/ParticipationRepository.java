package com.gamearena.repository;

import com.gamearena.model.Participation;
import com.gamearena.model.Tournament;
import com.gamearena.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParticipationRepository extends MongoRepository<Participation, String> {
    List<Participation> findByTournament(Tournament tournament);
    List<Participation> findByUser(User user);
    Optional<Participation> findByTournamentAndUser(Tournament tournament, User user);
    boolean existsByTournamentAndUser(Tournament tournament, User user);
    long countByTournament(Tournament tournament);
}
