package com.gamearena.repository;

import com.gamearena.model.Tournament;
import com.gamearena.model.User;
import com.gamearena.model.enums.TournamentStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TournamentRepository extends MongoRepository<Tournament, String> {
    List<Tournament> findByOrganizer(User organizer);
    List<Tournament> findByStatus(TournamentStatus status);
}
