package ru.malov.tournament.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import ru.malov.tournament.entity.MatchEntity;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends ListCrudRepository<MatchEntity, Long> {

    List<MatchEntity> findByTournamentIdOrderByRoundNumberAscPositionAsc(Long tournamentId);

    Optional<MatchEntity> findByTournamentIdAndId(Long tournamentId, Long id);

    @Modifying
    @Query("DELETE FROM matches WHERE tournament_id = :tournamentId")
    void deleteByTournamentId(long tournamentId);
}
