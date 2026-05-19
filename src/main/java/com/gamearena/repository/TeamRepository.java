package com.gamearena.repository;

import com.gamearena.model.Team;
import com.gamearena.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamRepository extends MongoRepository<Team, String> {
    Optional<Team> findByName(String name);
    List<Team> findByCaptain(User captain);
    boolean existsByName(String name);
}
