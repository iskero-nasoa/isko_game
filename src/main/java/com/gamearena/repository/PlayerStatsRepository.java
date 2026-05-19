package com.gamearena.repository;

import com.gamearena.model.PlayerStats;
import com.gamearena.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerStatsRepository extends MongoRepository<PlayerStats, String> {
    Optional<PlayerStats> findByUser(User user);
    List<PlayerStats> findAllByOrderByRatingDesc();
}
